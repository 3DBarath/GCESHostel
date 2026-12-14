// Student mobile numbers, end to end (fixture copy only). The fixture's students were set up
// before mobile numbers were collected, so the hostel app refuses them with PHONE_REQUIRED until
// one is given. One student gives theirs in the app; the hostel office gives the rest through the
// office API (logged), which is what the later fixture scripts then rely on.
const lib = require('./lib');
const { GH, call, check, summary, ghLogin, clientIp, testPhone, sleep } = lib;
const db = lib.db();
const q = async (t, p) => (await db.query(t, p)).rows;
const PW = 'Own@Pass123';
const as = (who, token, extra = {}) => ({ token, headers: { 'X-Forwarded-For': clientIp(who) }, ...extra });

(async () => {
  if (!/_e2e$/.test(lib.DB)) throw new Error('00_contacts.js changes student records; run it only on an _e2e database');
  await db.connect();

  const office = await ghLogin('OFF001', 'Office@123');
  check('Office admin signs in', office.status === 200, `${office.status}`);
  const O = (extra = {}) => as('OFF001', office.json.token, extra);
  const offId = (await q(`select id from users where register_number::text='OFF001' or id='OFF001'`))[0].id;

  // A plain student with no mobile number who can sign in.
  let stu = null;
  for (const row of await q(`select u.id, u.register_number::text reg from users u join students s on s.user_id=u.id
      where u.role='NONE' and u.is_enabled and s.phone_number is null and u.register_number is not null order by u.register_number`)) {
    const l = await ghLogin(row.reg, PW);
    if (l.status === 200) { stu = { ...row, token: l.json.token }; break; }
  }
  check('A student without a mobile number is available', !!stu);
  if (!stu) return summary();
  const S = (extra = {}) => as(stu.reg, stu.token, extra);

  // ── The app is closed until a mobile number is given ─────────────────
  let r = await call(GH, 'GET', '/api/student/contact', S());
  check('The student is told a mobile number is required', r.status === 200 && r.json.data.required === true && !r.json.data.phoneNumber, `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(GH, 'POST', '/api/update_token', S({ body: {} }));
  check('Other requests are refused with 428 PHONE_REQUIRED', r.status === 428 && /PHONE_REQUIRED/.test(r.text), `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(GH, 'GET', '/api/user/me', S());
  check('The profile still loads while the number is missing (the app needs it to show the gate)', r.status === 200, `${r.status}`);
  r = await call(GH, 'PUT', '/api/student/contact', S({ body: { phoneNumber: '12345' } }));
  check('An invalid number is refused', r.status === 400 && /10-digit/.test(r.text), `${r.status} ${r.text.slice(0, 160)}`);
  const own = testPhone(stu.reg);
  r = await call(GH, 'PUT', '/api/student/contact', S({ body: { phoneNumber: `+91 ${own.slice(0, 5)}-${own.slice(5)}` } }));
  check('The student saves their number; it is stored as 10 digits', r.status === 200 && r.json.data.phoneNumber === own && r.json.data.required === false, `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(GH, 'POST', '/api/update_token', S({ body: {} }));
  check('After saving, requests are no longer refused for the number', !/PHONE_REQUIRED/.test(r.text), `${r.status} ${r.text.slice(0, 160)}`);
  let audit = await q(`select actor_id, new_value from admin_audit_log where action_type='STUDENT_PHONE_CHANGED' and target_id=$1 order by id desc limit 1`, [stu.id]);
  check("The change is logged as the student's own", audit[0] && audit[0].actor_id === stu.id && audit[0].new_value === own, JSON.stringify(audit[0]));

  // ── Only the hostel office sees and changes students' details ────────
  r = await call(GH, 'GET', '/api/office/students/contacts', S());
  check('A student cannot list contacts', r.status === 403, `${r.status}`);
  const warden = await ghLogin('DW01', PW);
  if (warden.status === 200) {
    r = await call(GH, 'GET', `/api/office/students/${stu.id}`, as('DW01', warden.json.token));
    check('A warden cannot open the office student view', r.status === 403, `${r.status}`);
  }
  r = await call(GH, 'GET', `/api/office/students/${stu.id}`, O());
  const p = r.json && r.json.data;
  check('Office opens the student view with mobile, email, year and room status', r.status === 200 && p.phoneNumber === own && p.registerNo === stu.reg && 'email' in p && p.year && p.room && p.room.state,
    `${r.status} ${r.text.slice(0, 300)}`);
  r = await call(GH, 'GET', '/api/office/students/contacts', O());
  const list = (r.json && r.json.data) || [];
  check('Office lists room and mobile for every student', r.status === 200 && list.some((c) => c.studentId === stu.id && c.phoneNumber === own), `${r.status} ${list.length}`);

  // ── The office fills in the rest (the later fixture scripts sign in as these students) ──
  const missing = list.filter((c) => !c.phoneNumber);
  if (missing.length) {
    r = await call(GH, 'PUT', `/api/office/students/${missing[0].studentId}/phone`, O({ body: { phoneNumber: '555' } }));
    check('Office: an invalid number is refused', r.status === 400, `${r.status}`);
  }
  let saved = 0;
  const refused = [];
  for (const c of missing) {
    for (let i = 0; i < 5; i++) {
      r = await call(GH, 'PUT', `/api/office/students/${c.studentId}/phone`, O({ body: { phoneNumber: testPhone(c.studentId) } }));
      if (r.status !== 429) break;
      // The server limits bursts of requests from one address and says how long to wait.
      const wait = Number((r.text.match(/retry after (\d+)s/i) || [])[1] || 5);
      await sleep((wait + 1) * 1000);
    }
    if (r.status === 200) saved++; else refused.push(`${r.status} ${r.text.slice(0, 80)}`);
  }
  check(`Office records the mobile number of the other ${missing.length} students`, saved === missing.length, `${saved}/${missing.length} ${refused.slice(0, 2).join(' | ')}`);
  if (missing.length) {
    audit = await q(`select actor_id from admin_audit_log where action_type='STUDENT_PHONE_CHANGED' and target_id=$1 order by id desc limit 1`, [missing[0].studentId]);
    check('Office changes are logged with the office user', audit[0] && audit[0].actor_id === offId, JSON.stringify(audit[0]));
  }
  const left = await q(`select count(*)::int n from students where coalesce(phone_number,'')=''`);
  check('No student is left without a number', left[0].n === 0, String(left[0].n));

  await db.end();
  summary();
})().catch((e) => { console.error(e); process.exitCode = 1; });
