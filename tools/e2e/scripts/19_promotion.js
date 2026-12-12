// Department promotion and graduation, end to end (fixture copy only: it promotes and
// removes real fixture students). Covers the final-year removal and the cascade
// promotion with the graduates' last day, the stays they leave behind and the audit.
const lib = require('./lib');
const { GH, check, summary, ghLogin, clientIp } = lib;
const db = lib.db();
const q = async (t, p) => (await db.query(t, p)).rows;
const today = new Date(Date.now() + 5.5 * 3600e3).toISOString().slice(0, 10);
const addDays = (iso, n) => { const d = new Date(iso + 'T00:00:00Z'); d.setUTCDate(d.getUTCDate() + n); return d.toISOString().slice(0, 10); };

(async () => {
  if (!/_e2e$/.test(lib.DB)) throw new Error('19_promotion.js changes students; run it only on an _e2e database');
  await db.connect();
  const dev = (await ghLogin('DEV001', 'DevAdmin@123')).json.token;
  const D = (body) => ({ token: dev, headers: { 'X-Forwarded-For': clientIp('DEV001') }, body: { headId: 'DEV001', ...body } });
  const years = async (dept) => Object.fromEntries((await q(`select cast(u.register_number as text) reg, s.year from students s join users u on u.id=s.user_id where s.dept=$1`, [dept])).map((r) => [r.reg, r.year]));
  const auditCount = async (type) => Number((await q(`select count(*) n from admin_audit_log where action_type=$1`, [type]))[0].n);

  // ── Wrong confirmation changes nothing ───────────────────────────────
  const mech0 = await years('MECH');
  let r = await lib.call(GH, 'POST', '/api/admin/manage/students/promote-cascade', D({ dept: 'MECH', confirmation: 'delete year 4' }));
  check('A promotion without the exact confirmation text is refused', r.status === 400, `${r.status} ${r.text.slice(0, 120)}`);
  check('... and no year changed', JSON.stringify(await years('MECH')) === JSON.stringify(mech0));

  // ── Cascade promotion of one department ──────────────────────────────
  const cascades = await auditCount('CASCADE_PROMOTE');
  r = await lib.call(GH, 'POST', '/api/admin/manage/students/promote-cascade', D({ dept: 'MECH', confirmation: 'DELETE YEAR 4' }));
  check('DEV001 promotes MECH (year 3 to 4, year 1 to 2)', r.status === 200, `${r.status} ${r.text.slice(0, 160)}`);
  const mech1 = await years('MECH');
  const moved = Object.keys(mech0).every((reg) => mech1[reg] === mech0[reg] + 1);
  check('Every MECH student moved up exactly one year', moved && Object.keys(mech1).length === Object.keys(mech0).length, JSON.stringify({ before: mech0, after: mech1 }));
  check('The promotion is in the audit log, attributed to DEV001', (await auditCount('CASCADE_PROMOTE')) === cascades + 1 &&
    (await q(`select actor_id from admin_audit_log where action_type='CASCADE_PROMOTE' order by id desc limit 1`))[0].actor_id === 'DEV001');

  // ── Final-year removal with the graduates' last day ──────────────────
  const finalYear = Object.keys(mech1).filter((reg) => mech1[reg] === 4);
  r = await lib.call(GH, 'DELETE', '/api/admin/manage/students/final-year', D({ dept: 'MECH', confirmation: 'DELETE YEAR 4', lastDay: addDays(today, 1) }));
  check('A last day after today is refused for graduates (future departures are planned in the Office)', r.status === 400, `${r.status} ${r.text.slice(0, 160)}`);
  const lastDay = addDays(today, -1);
  const deletes = await auditCount('FINAL_YEAR_DELETE');
  r = await lib.call(GH, 'DELETE', '/api/admin/manage/students/final-year', D({ dept: 'MECH', confirmation: 'DELETE YEAR 4', lastDay }));
  check(`DEV001 removes the ${finalYear.length} MECH final-year students`, r.status === 200 && finalYear.length > 0, `${r.status} ${r.text.slice(0, 160)}`);
  const gone = await q(`select count(*) n from users where register_number = any($1::bigint[])`, [finalYear]);
  check('Their accounts are removed', Number(gone[0].n) === 0);
  const stays = await q(`select register_no reg, exit_reason, to_char(last_day,'YYYY-MM-DD') l, exit_via, exit_processed_by by from student_hostel_stays where register_no = any($1) and exit_processed_at is not null order by id desc`, [finalYear]);
  check('Each graduate keeps a closed stay: GRADUATED, the given last day, via FINAL_YEAR_DELETE, by DEV001',
    finalYear.every((reg) => stays.some((s) => s.reg === reg && s.exit_reason === 'GRADUATED' && s.l === lastDay && s.exit_via === 'FINAL_YEAR_DELETE' && s.by === 'DEV001')), JSON.stringify(stays));
  const audit = (await q(`select actor_id, previous_value, new_value from admin_audit_log where action_type='FINAL_YEAR_DELETE' order by id desc limit 1`))[0];
  check('The removal is in the audit log with the count, department and last day',
    (await auditCount('FINAL_YEAR_DELETE')) === deletes + 1 && audit.actor_id === 'DEV001' && audit.new_value.includes(lastDay) && audit.new_value.includes('MECH'), JSON.stringify(audit));

  // ── Cascade promotion that graduates final years ─────────────────────
  const ece0 = await years('ECE');
  await lib.call(GH, 'POST', '/api/admin/manage/students/promote-cascade', D({ dept: 'ECE', confirmation: 'DELETE YEAR 4' }));
  const ece1 = await years('ECE');
  const eceFinal = Object.keys(ece1).filter((reg) => ece1[reg] === 4);
  r = await lib.call(GH, 'POST', '/api/admin/manage/students/promote-cascade', D({ dept: 'ECE', confirmation: 'DELETE YEAR 4', lastDay }));
  check(`A second ECE promotion graduates its ${eceFinal.length} final-year student(s)`, r.status === 200 && eceFinal.length > 0, `${r.status} ${r.text.slice(0, 160)}`);
  const eceStays = await q(`select register_no reg, exit_reason, to_char(last_day,'YYYY-MM-DD') l, exit_via from student_hostel_stays where register_no = any($1) and exit_processed_at is not null`, [eceFinal]);
  check('Graduates of the promotion keep a closed stay: GRADUATED, the given last day, via CASCADE_PROMOTION',
    eceFinal.every((reg) => eceStays.some((s) => s.reg === reg && s.exit_reason === 'GRADUATED' && s.l === lastDay && s.exit_via === 'CASCADE_PROMOTION')), JSON.stringify(eceStays));
  const ece2 = await years('ECE');
  check('The other ECE students are two years up from where they started', Object.keys(ece0).filter((reg) => ece0[reg] <= 2).every((reg) => ece2[reg] === ece0[reg] + 2), JSON.stringify({ ece0, ece2 }));

  await db.end();
  summary();
})().catch(async (e) => { console.error(e); process.exitCode = 1; try { await db.end(); } catch {} });
