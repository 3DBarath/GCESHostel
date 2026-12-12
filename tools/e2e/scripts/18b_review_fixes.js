// Fixes from the server-side review: staff role changes are audited, a wrongly recorded
// stay date can be cleared, one past-date limit (4 years), Mess Reduction auto-accept
// changes name the person, the daily limit row exists, and the old ?token= sign-on
// link is still accepted (switchable) for installed Android builds.
// Workflows go through the applications' APIs; the database is only read.
const lib = require('./lib');
const { GH, MR, check, summary, ghLogin, clientIp, sleep } = lib;
const PW = 'Own@Pass123';

async function call(...args) {
  for (let i = 0; i < 8; i++) {
    const r = await lib.call(...args);
    if (r.status !== 429) return r;
    const m = /retry after (\d+)s/i.exec(r.text);
    await sleep(((m ? Number(m[1]) : 30) + 1) * 1000);
  }
  throw new Error('rate limited');
}
const db = lib.db();
const q = async (t, p) => (await db.query(t, p)).rows;
const as = (who, token, extra = {}) => ({ token, headers: { 'X-Forwarded-For': clientIp(who) }, ...extra });
const istToday = () => new Date(Date.now() + 330 * 60000).toISOString().slice(0, 10);
const shift = (iso, { years = 0, months = 0, days = 0 }) => {
  const d = new Date(iso + 'T00:00:00Z');
  d.setUTCFullYear(d.getUTCFullYear() + years, d.getUTCMonth() + months, d.getUTCDate() + days);
  return d.toISOString().slice(0, 10);
};
const dstr = (v) => (v instanceof Date ? new Date(v.getTime() + 330 * 60000).toISOString().slice(0, 10) : v);

(async () => {
  await db.connect();
  const today = istToday();
  const off = (await ghLogin('OFF001', 'Office@123')).json.token;
  const O = (extra = {}) => as('OFF001', off, extra);

  // ── A. Mess Reduction creates its daily limit setting at start ─────────
  const limitRow = await q(`select setting_value from mr_system_settings where setting_key='DAILY_SUBMISSION_LIMIT'`);
  check('Mess Reduction has a DAILY_SUBMISSION_LIMIT row (no hidden code default)', limitRow.length === 1 && /^\d+$/.test(limitRow[0].setting_value), JSON.stringify(limitRow));

  // ── B. Changing a staff member's role in Office is audited ─────────────
  const fa = (await q(`select role from users where id='FA01'`))[0];
  const newRole = fa.role === 'STAFF_MESS' ? 'STAFF_NORMAL' : 'STAFF_MESS';
  const before = Number((await q(`select count(*) n from admin_audit_log where action_type='ROLE_CHANGE' and target_id='FA01'`))[0].n);
  let r = await call(GH, 'PUT', '/api/admin/manage/staffs', O({ body: { targetId: 'FA01', role: newRole } }));
  check('Office changes a staff member\'s role', r.status === 200, `${r.status} ${r.text.slice(0, 160)}`);
  let audit = await q(`select actor_id, previous_value, new_value from admin_audit_log where action_type='ROLE_CHANGE' and target_id='FA01' order by id desc limit 1`);
  check('The role change is in the audit log with the office user and both roles',
    audit[0] && audit[0].actor_id === 'OFF001' && audit[0].previous_value === fa.role && audit[0].new_value === newRole, JSON.stringify(audit[0]));
  r = await call(GH, 'PUT', '/api/admin/manage/staffs', O({ body: { targetId: 'FA01', phoneNumber: '9000000001' } }));
  const after = Number((await q(`select count(*) n from admin_audit_log where action_type='ROLE_CHANGE' and target_id='FA01'`))[0].n);
  check('Editing other details writes no role-change entry', r.status === 200 && after === before + 1, `${r.status} ${before} -> ${after}`);
  r = await call(GH, 'PUT', '/api/admin/manage/staffs', O({ body: { targetId: 'FA01', role: fa.role } }));
  check('The role is changed back (audited again)', r.status === 200 &&
    Number((await q(`select count(*) n from admin_audit_log where action_type='ROLE_CHANGE' and target_id='FA01'`))[0].n) === before + 2, `${r.status}`);

  // ── C. Stay dates: clear a wrong date, one 4-year limit ────────────────
  const stay = (await q(`select id, joined_on, version from student_hostel_stays
                          where exit_processed_at is null and planned_last_day is null and joined_on is not null
                          order by id limit 1`))[0];
  const original = dstr(stay.joined_on);
  r = await call(GH, 'PUT', `/api/office/stays/${stay.id}`, O({ body: { joinedOn: '', reason: 'E2E: joining date was entered by mistake' } }));
  let row = (await q(`select joined_on from student_hostel_stays where id=$1`, [stay.id]))[0];
  check('Office clears a wrongly recorded joining date', r.status === 200 && row.joined_on === null, `${r.status} ${r.text.slice(0, 160)} -> ${row.joined_on}`);
  const corrected = await q(`select action, actor_id from student_stay_audit where stay_id=$1 order by id desc limit 1`, [stay.id]);
  check('Clearing is in the stay history with the office user', corrected[0] && corrected[0].action === 'CORRECTED' && corrected[0].actor_id === 'OFF001', JSON.stringify(corrected[0]));
  const threeAndHalf = shift(today, { years: -3, months: -6 });
  r = await call(GH, 'PUT', `/api/office/stays/${stay.id}`, O({ body: { joinedOn: threeAndHalf, reason: 'E2E: final-year joining date from the register' } }));
  check('A joining date 3.5 years back (a final-year student) is accepted', r.status === 200, `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(GH, 'PUT', `/api/office/stays/${stay.id}`, O({ body: { joinedOn: shift(today, { years: -4, days: -2 }), reason: 'E2E: date older than any course' } }));
  check('A joining date more than 4 years back is refused', r.status === 400 && /4 years/.test(r.text), `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(GH, 'PUT', `/api/office/stays/${stay.id}`, O({ body: { joinedOn: original, reason: 'E2E: restore the recorded joining date' } }));
  row = (await q(`select joined_on from student_hostel_stays where id=$1`, [stay.id]))[0];
  check('The original joining date is restored', r.status === 200 && dstr(row.joined_on) === original, `${r.status} ${dstr(row.joined_on)}`);

  // ── D. Mess Reduction auto-accept changes name the signed-in person ────
  r = await call(MR, 'POST', '/api/staff/login', { body: { userName: 'DW01', password: PW } });
  check('DW01 signs in to Mess Reduction', r.status === 200 && r.json.token, `${r.status} ${r.text.slice(0, 160)}`);
  const dw = r.json.token;
  r = await call(MR, 'POST', '/api/hostelStaff/staff/auto-accept', {
    token: dw, body: { enabled: false, fromDate: today, toDate: shift(today, { days: 3 }), reason: 'E2E attribution check' }
  });
  check('DW01 saves auto-accept settings', r.status === 200, `${r.status} ${r.text.slice(0, 160)}`);
  const aa = (await q(`select updated_by from mr_auto_accept_settings where username=$1`, [r.json && r.json.username]))[0];
  check('The settings record who changed them', aa && /DW01/.test(aa.updated_by || ''), JSON.stringify(aa));
  const mrAudit = (await q(`select performed_by, message from mr_audit_log where event_type='AUTO_ACCEPT_SETTINGS_CHANGE' order by id desc limit 1`))[0];
  check('The change is in the Mess Reduction audit log with the person and the new values',
    mrAudit && /DW01/.test(mrAudit.performed_by) && /E2E attribution check/.test(mrAudit.message), JSON.stringify(mrAudit));

  // ── E. The old ?token= link still works for installed Android builds ───
  const wd = await ghLogin('WD01', PW);
  r = await call(GH, 'GET', `/api/auth/messreduction-sso?token=${encodeURIComponent(wd.json.token)}`, { headers: { 'X-Forwarded-For': clientIp('WD01') } });
  check('The old ?token= sign-on link is still accepted by default', r.status === 200 && /<form/i.test(r.text), `${r.status} ${r.text.slice(0, 120)}`);

  await db.end();
  summary();
})().catch(async (e) => { console.error(e); process.exitCode = 1; try { await db.end(); } catch {} });
