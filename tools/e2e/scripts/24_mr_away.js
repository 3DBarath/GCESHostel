// The 2026-12-18 rules, end to end through the real applications:
//  - A student away on an approved mess reduction (from the day after leaving to the day
//    before arrival) is left out of the food count and token counts; from the leaving day
//    they cannot mark present, book tokens or change meals, and they are marked away.
//  - The student's token history, month by month and by token type.
//  - Office food and token reports filtered by year and department.
//  - Mess Reduction uses the phone number of the central profile (no prompt) and its
//    administrator sees each student's reductions, read-only.
// This script only reads the database; every change goes through the APIs.
const lib = require('./lib');
const { GH, MR, check, summary, ghLogin, clientIp, sleep, recordStudentRoom, mrOfficeVerify, testPhone } = lib;
const PW = 'Own@Pass123';

const db = lib.db();
const q = async (t, p) => (await db.query(t, p)).rows;
// What a student does when the app asks first: save their mobile number, record their room.
// Returns true when the app lets the student through (no 428 gate).
async function readyForApp(reg, token) {
  const headers = { 'X-Forwarded-For': clientIp(reg) };
  for (let i = 0; i < 3; i++) {
    const gate = await call(GH, 'GET', '/api/student/mess-reduction-lock', { token, headers });
    if (gate.status === 200) return true;
    const code = gate.json && gate.json.code;
    if (code === 'PHONE_REQUIRED') await call(GH, 'PUT', '/api/student/contact', { token, headers, body: { phoneNumber: testPhone(reg) } });
    else if (code === 'ROOM_UPDATE_REQUIRED') await recordStudentRoom(reg, PW, '4105');
    else return false;
  }
  return false;
}
const short = (r) => `${r.status} ${String(r.text).slice(0, 220)}`;
const istNow = () => new Date(Date.now() + 5.5 * 3600 * 1000);
const istToday = () => istNow().toISOString().slice(0, 10);
const addDays = (iso, n) => { const d = new Date(iso + 'T00:00:00Z'); d.setUTCDate(d.getUTCDate() + n); return d.toISOString().slice(0, 10); };
const weekday = (iso) => ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'][new Date(iso + 'T00:00:00Z').getUTCDay()];
const normPhone = (p) => { const d = String(p || '').replace(/\D/g, '').replace(/^(91|0)(?=\d{10}$)/, ''); return /^[6-9]\d{9}$/.test(d) ? d : null; };

async function call(...args) {
  for (let i = 0; i < 8; i++) {
    const r = await lib.call(...args);
    if (r.status !== 429) return r;
    const m = /retry after (\d+)s/i.exec(r.text);
    await sleep(((m ? Number(m[1]) : 30) + 1) * 1000);
  }
  throw new Error('rate limited');
}

(async () => {
  await db.connect();
  const today = istToday();
  // 5 days between leaving and arrival: more than the 3-day minimum, so the request is valid.
  const arrival = addDays(today, 6);
  const off = (await ghLogin('OFF001', 'Office@123')).json.token;
  const O = (extra = {}) => ({ token: off, headers: { 'X-Forwarded-For': clientIp('OFF001') }, ...extra });

  // ── 1. A student with a deputy warden for their group and no open request ─
  const cands = await q(`SELECT CAST(u.register_number AS text) AS reg, u.id, UPPER(s.gender) AS gender, s.year, s.dept, s.phone_number AS phone
    FROM students s JOIN users u ON u.id = s.user_id
    WHERE u.is_enabled AND s.year BETWEEN 1 AND 4 AND UPPER(s.gender) IN ('MALE','FEMALE')
      AND EXISTS (SELECT 1 FROM staff_app_roles x WHERE x.app = 'MESS_REDUCTION' AND x.role = 'DEPUTY_WARDEN' AND x.revoked_at IS NULL
                  AND UPPER(x.gender) = UPPER(s.gender) AND x.year = s.year)
      AND NOT EXISTS (SELECT 1 FROM mr_reduction_form f JOIN mr_student_details d ON d.student_id = f.student_id
                      WHERE TRIM(d.register_no) = CAST(u.register_number AS text) AND f.is_active AND f.deleted_by_student = false)
    ORDER BY u.register_number`);
  let st = null;
  for (const c of cands) {
    const g = await ghLogin(c.reg, PW);
    if (g.status !== 200 || !g.json.token) continue;
    if (!(await readyForApp(c.reg, g.json.token))) continue;
    c.phone = (await q(`SELECT phone_number FROM students WHERE user_id = $1`, [c.id]))[0].phone_number;
    const m = await call(MR, 'POST', '/api/auth/login', { body: { identifier: c.reg, password: PW } });
    if (m.status !== 200 || !m.json.token) continue;
    st = { ...c, gh: g.json.token, mr: m.json.token, sid: m.json.studentId || (m.json.student && m.json.student.studentId), login: m.json };
    break;
  }
  check('A student with a deputy warden for their hostel and year was found', !!st, `${cands.length} candidates`);
  if (!st) { summary(); await db.end(); return; }
  console.log(`      student ${st.reg} (${st.gender}, year ${st.year}, ${st.dept})`);
  const S = (extra = {}) => ({ token: st.gh, headers: { 'X-Forwarded-For': clientIp(st.reg) }, ...extra });

  // ── 2. Mess Reduction takes the phone from the central profile ─────────
  check('Mess Reduction does not ask the student for a mobile or roll number', st.login.onboardingRequired !== true, JSON.stringify(st.login).slice(0, 200));
  const mrPhone = (await q(`SELECT phone_no FROM mr_student_details WHERE TRIM(register_no) = $1`, [st.reg]))[0];
  const want = normPhone(st.phone);
  if (want) {
    const clash = (await q(`SELECT count(*)::int n FROM mr_student_details WHERE phone_no = $1 AND TRIM(register_no) <> $2`, [want, st.reg]))[0].n;
    if (!clash) check('Mess Reduction holds the phone number of the central profile', mrPhone && mrPhone.phone_no === want, `${JSON.stringify(mrPhone)} vs ${want}`);
  } else console.log('      (central phone missing or not a mobile number; nothing to copy)');

  // ── 3. Before the reduction: the student eats tomorrow ───────────────
  const r0 = await call(GH, 'POST', '/api/update_attendance', S({ body: { id: st.id, state: true } }));
  const present = (await q(`SELECT attendance FROM students WHERE user_id = $1`, [st.id]))[0].attendance;
  check('Before the reduction the student marks present', r0.status === 200 && present === true, short(r0));
  const hour = istNow().getUTCHours();
  if (hour !== 11) {
    const r = await call(GH, 'POST', '/api/smart/next-day', S({ body: { userId: st.id, next_day_bf: true, next_day_ln: true, next_day_dn: true } }));
    check('Before the reduction the student confirms all three meals for the counted day', r.status === 200, short(r));
  }
  const countDay = addDays(today, hour >= 12 ? 2 : 1);
  // A token on one of the away days (between leaving and arrival) that is still open for booking.
  let tok = null, tokDay = null, booked = false;
  for (let d = 1; !booked && addDays(today, d) < arrival; d++) {
    const day = addDays(today, d);
    const t = (await q(`SELECT id, token_name FROM menu_tokens WHERE day = $1 AND is_halted = false ORDER BY id LIMIT 1`, [weekday(day)]))[0];
    if (!t) continue;
    const r = await call(GH, 'POST', '/api/update_token', S({ body: { id: st.id, tokenName: t.token_name, isToken: true, isAlwaysToken: false, tokenId: Number(t.id) } }));
    console.log(`      booking ${t.token_name} for ${day} before the reduction: ${short(r)}`);
    if (r.status === 200) { tok = t; tokDay = day; booked = true; }
  }
  await sleep(31000); // the live count is cached for 30 s
  const stats = async () => (await call(GH, 'GET', '/api/smart/stats/tomorrow', O())).json;
  const tokenCount = async () => {
    const r = await call(GH, 'GET', `/api/tokens/stats?date=${tokDay}`, O());
    const item = ((r.json && r.json.data && r.json.data.stats) || []).find((x) => tok && x.tokenName === tok.token_name);
    return item ? Number(item.totalCount) : 0;
  };
  const before = await stats();
  const tokensBefore = await tokenCount();

  // ── 4. A reduction from today to arrival in 4 days, fully approved ────
  await recordStudentRoom(st.reg, PW, '4105');
  let r = await call(MR, 'POST', `/api/student-form/StudentForm/${st.sid}`, { token: st.mr,
    body: { leaveDate: today, leaveTime: '23:00', arrivalDate: arrival, arrivalTime: '18:00', reason: 'E2E: going home (away lock)' } });
  check(`The student asks for a reduction from today (${today}) to ${arrival}`, r.status === 200 || r.status === 201, short(r));
  const formId = r.json && (r.json.formId || r.json.id);
  const staffTok = {};
  const staff = async (who, role) => {
    const k = `${who}:${role || ''}`;
    if (!staffTok[k]) staffTok[k] = (await call(MR, 'POST', '/api/staff/login', { body: { userName: who, password: PW, ...(role ? { role } : {}) } })).json.token;
    return staffTok[k];
  };
  const dw = (await q(`SELECT user_id FROM staff_app_roles WHERE app = 'MESS_REDUCTION' AND role = 'DEPUTY_WARDEN' AND revoked_at IS NULL AND UPPER(gender) = $1 AND year = $2`, [st.gender, st.year]))[0].user_id;
  r = await call(MR, 'PATCH', `/api/hostelStaff/staff/deputyWarden/${formId}?action=Approve`, { token: await staff(dw) });
  check(`${dw} approves`, r.status === 200, short(r));
  r = await call(MR, 'PATCH', `/api/hostelStaff/staff/warden/${formId}?action=Approve`, { token: await staff('WD01', 'Warden') });
  check('WD01 approves', r.status === 200, short(r));
  const of = await staff('OF02', 'Office');
  await mrOfficeVerify(of, formId);
  r = await call(MR, 'PATCH', `/api/hostelStaff/staff/office/${formId}?action=Approve`, { token: of });
  check('The office gives final approval', r.status === 200, short(r));

  // ── 5. The app is locked for the student ──────────────────────────────
  r = await call(GH, 'GET', '/api/student/mess-reduction-lock', S());
  const lock = r.json && r.json.data;
  check('The app reports the lock with the leaving day and the day they are back', r.status === 200 && lock && lock.locked === true && lock.leaveDate === today && lock.backOn === arrival, short(r));
  r = await call(GH, 'POST', '/api/update_attendance', S({ body: { id: st.id, state: true } }));
  check('The student cannot mark present while away', r.status === 400 && /mess reduction/i.test(r.text) && r.text.includes(arrival.slice(8, 10).replace(/^0/, '')), short(r));
  if (tok) {
    r = await call(GH, 'POST', '/api/update_token', S({ body: { id: st.id, tokenName: tok.token_name, isToken: true, isAlwaysToken: false, tokenId: Number(tok.id) } }));
    check('The student cannot book a token while away', r.status === 400 && /mess reduction/i.test(r.text), short(r));
  }
  if (hour !== 11) {
    r = await call(GH, 'POST', '/api/smart/next-day', S({ body: { userId: st.id, next_day_bf: false, next_day_ln: true, next_day_dn: true } }));
    check('The student cannot change meals while away', r.status === 400 && /mess reduction/i.test(r.text), short(r));
  }

  // ── 6. Counts leave the student out on the days away ──────────────────
  await sleep(31000);
  const after = await stats();
  if (hour !== 11) {
    const g = st.gender === 'MALE' ? 'male' : 'female';
    const drop = (k) => (before[k] || 0) - (after[k] || 0);
    check(`Tomorrow's food count (${countDay}) drops by the student's three meals`,
      // Fields equal to 0 are left out of the JSON, so a missing field is 0.
      drop('total_bf') === 1 && drop('total_ln') === 1 && drop('total_dn') === 1 && drop(`${g}_bf`) === 1,
      `before ${JSON.stringify([before.total_bf, before.total_ln, before.total_dn])} after ${JSON.stringify([after.total_bf, after.total_ln, after.total_dn])}`);
  }
  if (booked) {
    const tokensAfter = await tokenCount();
    check(`The ${tok.token_name} count for ${tokDay} (an away day) drops by the student's booking`, tokensBefore - tokensAfter === 1, `${tokensBefore} -> ${tokensAfter}`);
  } else console.log('      (no token could be booked on an away day; token count drop not checked)');
  if (tok) {
    r = await call(GH, 'POST', '/api/update_token', S({ body: { id: st.id, tokenName: tok.token_name, isToken: false, isAlwaysToken: false, tokenId: Number(tok.id) } }));
    check('Cancelling a token is still allowed while away', r.status === 200, short(r));
  }

  // ── 7. Token history for the student ─────────────────────────────────
  const withHistory = (await q(`SELECT student_id FROM student_token_history GROUP BY student_id ORDER BY count(*) DESC LIMIT 20`)).map((x) => x.student_id);
  let histChecked = false;
  for (const id of withHistory) {
    const reg = (await q(`SELECT CAST(register_number AS text) AS reg FROM users WHERE id = $1`, [id]))[0];
    if (!reg || !reg.reg) continue;
    const g = await ghLogin(reg.reg, PW);
    if (g.status !== 200) continue;
    if (!(await readyForApp(reg.reg, g.json.token))) continue;
    r = await call(GH, 'GET', '/api/student/tokens/history?months=36', { token: g.json.token, headers: { 'X-Forwarded-For': clientIp(reg.reg) } });
    const got = (r.json && r.json.data) || [];
    const want = await q(`SELECT to_char(date, 'YYYY-MM') AS m, TRIM(token_name) AS t, count(*)::int n FROM student_token_history
      WHERE student_id = $1 AND date >= date_trunc('month', now()) - interval '35 months' AND TRIM(COALESCE(token_name, '')) <> '' GROUP BY 1, 2`, [id]);
    const flat = got.flatMap((mo) => mo.tokens.map((t) => `${mo.month}/${t.name}/${t.count}`)).sort();
    const exp = want.map((w) => `${w.m}/${w.t}/${w.n}`).sort();
    check('A student sees their tokens month by month and by type, as recorded', r.status === 200 && JSON.stringify(flat) === JSON.stringify(exp) && got.every((mo) => mo.total === mo.tokens.reduce((a, t) => a + t.count, 0)),
      `${flat.slice(0, 6).join(', ')} | expected ${exp.slice(0, 6).join(', ')}`);
    histChecked = true;
    break;
  }
  check('A student with token history was found to check the history', histChecked);
  r = await call(GH, 'GET', '/api/student/tokens/history', O());
  check('Staff have no student token history', r.status === 403, short(r));

  // ── 8. Office reports filtered by year and department ────────────────
  const xlsx = (rr) => rr.status === 200 && /spreadsheetml/.test(rr.headers['content-type'] || '');
  r = await call(GH, 'GET', `/api/reports/tokens/monthly?year=2026&month=11&gender=ALL&studyYear=${st.year}&dept=${encodeURIComponent(st.dept)}`, O());
  check('The token report can be filtered by year and department', xlsx(r) && /year/.test(r.headers['content-disposition'] || ''), `${r.status} ${r.headers['content-disposition']}`);
  r = await call(GH, 'GET', `/api/reports/food/monthly?year=2026&month=12&gender=MALE&studyYear=${st.year}&dept=${encodeURIComponent(st.dept)}`, O());
  check('The food report can be filtered by hostel, year and department', xlsx(r), `${r.status} ${r.headers['content-type']}`);
  r = await call(GH, 'GET', `/api/reports/food/monthly?year=2026&month=12&dept=${encodeURIComponent("x'; drop table users;--")}`, O());
  check('A department filter that is not a department name is refused', r.status === 400, `${r.status}`);

  // ── 9. The Mess Reduction administrator: read-only reduction history ──
  const adm = await staff('OF02', 'ADMIN');
  r = await call(MR, 'GET', `/api/admin/students?search=${st.reg}`, { token: adm });
  const rowsList = (r.json && (r.json.content || r.json.students || r.json.data || r.json)) || [];
  const row = Array.isArray(rowsList) ? rowsList.find((x) => String(x.registerNo || x.regNo || '').trim() === st.reg) : null;
  check('The administrator sees the student with their approved reductions', r.status === 200 && row && row.approvedReductions >= 1, short(r));
  if (row) {
    const id = row.studentId || row.id;
    r = await call(MR, 'GET', `/api/admin/students/${id}/reductions`, { token: adm });
    const list = Array.isArray(r.json) ? r.json : (r.json && (r.json.content || r.json.data)) || [];
    check('The administrator sees each request with its status', r.status === 200 && list.some((f) => Number(f.formId || f.id) === Number(formId)), short(r));
  }
  r = await call(MR, 'PUT', '/api/admin/staff-credentials/1', { token: adm, body: { gmail: 'x@test.local' } });
  check('The administrator can no longer edit staff positions', r.status === 404 || r.status === 405, `${r.status}`);

  if (!formId) { console.log('      (no approved request; the away job is not checked)'); summary(); await db.end(); return; }
  // ── 10. Marked away by the server (the job runs every 10 minutes) ─────
  let att = null;
  for (let i = 0; i < 66; i++) {
    att = (await q(`SELECT attendance FROM students WHERE user_id = $1`, [st.id]))[0].attendance;
    if (att === false) break;
    await sleep(10000);
  }
  check('The server marks the student away on the leaving day', att === false, `attendance ${att}`);

  summary();
  await db.end();
})().catch((e) => { console.error(e); process.exitCode = 1; });
