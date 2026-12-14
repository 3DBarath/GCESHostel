// The 2026-12-14 rules, end to end through the real applications:
//  - Mess Reduction: no deputy warden for a hostel and year blocks new requests; a new
//    request may not overlap an approved one; a request still waiting after its leaving
//    day expires (and the student is told).
//  - Staff notices of Mess Reduction and Outpass reach staff only through the GCES Hostel
//    app (signed /api/internal/staff-notice), never students.
//  - Responsibility gaps for the Office staff page.
//  - Mess billing: extra expense items for one month, and a month with waiting requests
//    cannot be finalized.
// This script only reads the database; every change goes through the APIs.
const path = require('path');
const crypto = require('crypto');
const lib = require('./lib');
const { GH, MR, check, summary, ghLogin, clientIp, sleep, recordStudentRoom } = lib;
const PW = 'Own@Pass123';

const db = lib.db();
const q = async (t, p) => (await db.query(t, p)).rows;
const short = (r) => `${r.status} ${String(r.text).slice(0, 200)}`;
const istToday = () => new Date(Date.now() + 5.5 * 3600 * 1000).toISOString().slice(0, 10);
const addDays = (iso, n) => { const d = new Date(iso + 'T00:00:00Z'); d.setUTCDate(d.getUTCDate() + n); return d.toISOString().slice(0, 10); };
const hostelName = (g) => (g === 'FEMALE' ? 'Girls hostel' : 'Boys hostel');

async function call(...args) {
  for (let i = 0; i < 8; i++) {
    const r = await lib.call(...args);
    if (r.status !== 429) return r;
    const m = /retry after (\d+)s/i.exec(r.text);
    await sleep(((m ? Number(m[1]) : 30) + 1) * 1000);
  }
  throw new Error('rate limited');
}

async function mrStudent(reg) {
  const r = await call(MR, 'POST', '/api/auth/login', { body: { identifier: reg, password: PW } });
  if (r.status !== 200 || !r.json || !r.json.token) return null;
  await call(MR, 'POST', '/api/student/complete-profile', { token: r.json.token, body: { phoneNo: '9876500' + reg.slice(-3), rollNo: '' } });
  return { token: r.json.token, sid: r.json.studentId || (r.json.student && r.json.student.studentId) };
}

(async () => {
  await db.connect();
  const today = istToday();

  // ── 1. Responsibility gaps ────────────────────────────────────────────
  const dev = (await ghLogin('DEV001', 'DevAdmin@123')).json.token;
  const D = (extra = {}) => ({ token: dev, headers: { 'X-Forwarded-For': clientIp('DEV001') }, ...extra });
  let r = await call(GH, 'GET', '/api/admin/manage/app-access/gaps', D());
  check('The office administrator can list responsibility gaps', r.status === 200 && r.json.data && Array.isArray(r.json.data.gaps), short(r));
  const gaps = (r.json && r.json.data && r.json.data.gaps) || [];
  const noApp = ((r.json && r.json.data && r.json.data.staffWithoutApp) || []).map((s) => s.userId).sort();
  const expectedNoApp = (await q(`SELECT DISTINCT u.id FROM staff_app_roles x JOIN users u ON u.id = x.user_id
    WHERE x.revoked_at IS NULL AND u.is_enabled AND (u.disabled_until IS NULL OR u.disabled_until < now())
      AND (u.fcm_token IS NULL OR u.fcm_token = '') ORDER BY u.id`)).map((x) => x.id).sort();
  check('Staff with a responsibility but no phone signed in to the GCES Hostel app are listed', JSON.stringify(noApp) === JSON.stringify(expectedNoApp),
    `expected ${expectedNoApp.join(', ')} | listed ${noApp.join(', ')}`);
  const expectedDw = (await q(`
    SELECT g.gender, g.year FROM (
      SELECT UPPER(s.gender) AS gender, s.year FROM students s JOIN users u ON u.id = s.user_id
      WHERE s.year BETWEEN 1 AND 4 AND u.is_enabled AND UPPER(s.gender) IN ('MALE','FEMALE') GROUP BY 1, 2) g
    WHERE NOT EXISTS (SELECT 1 FROM staff_app_roles x JOIN users su ON su.id = x.user_id
      WHERE x.app = 'MESS_REDUCTION' AND x.role = 'DEPUTY_WARDEN' AND x.revoked_at IS NULL AND su.is_enabled
        AND (su.disabled_until IS NULL OR su.disabled_until < now()) AND UPPER(x.gender) = g.gender AND x.year = g.year)`))
    .map((x) => `${hostelName(x.gender)}, Year ${x.year}`).sort();
  const listedDw = gaps.filter((g) => g.app === 'MESS_REDUCTION' && g.role === 'DEPUTY_WARDEN').map((g) => g.scope).sort();
  check('Deputy warden gaps match the records (each hostel and year with students and no enabled holder)',
    JSON.stringify(expectedDw) === JSON.stringify(listedDw), `expected ${expectedDw.join('; ')} | listed ${listedDw.join('; ')}`);
  console.log(`      gaps listed: ${gaps.map((g) => `${g.appLabel} ${g.roleLabel} (${g.scope})`).join('; ') || 'none'}`);

  // ── 2. No deputy warden: the student cannot send a request ────────────
  const gapScopes = new Set(expectedDw);
  const cands = await q(`SELECT CAST(u.register_number AS text) AS reg, UPPER(s.gender) AS gender, s.year FROM students s JOIN users u ON u.id = s.user_id
    WHERE u.is_enabled AND s.year BETWEEN 1 AND 4 ORDER BY u.register_number`);
  let blockedTested = false;
  for (const c of cands.filter((x) => gapScopes.has(`${hostelName(x.gender)}, Year ${x.year}`))) {
    const st = await mrStudent(c.reg);
    if (!st) continue;
    await recordStudentRoom(c.reg, PW, '4101');
    const before = (await q(`SELECT count(*)::int n FROM mr_reduction_form f JOIN mr_student_details s ON s.student_id = f.student_id WHERE s.register_no = $1`, [c.reg]))[0].n;
    r = await call(MR, 'GET', `/api/student-form/Student/${st.sid}`, { token: st.token });
    const reason = r.json && r.json.hostel && r.json.hostel.blockedReason;
    check(`The request form of ${c.reg} (${hostelName(c.gender)}, Year ${c.year}) says why it cannot be sent`, /no deputy warden/i.test(reason || ''), `${r.status} ${reason}`);
    r = await call(MR, 'POST', `/api/student-form/StudentForm/${st.sid}`, { token: st.token,
      body: { leaveDate: addDays(today, 2), leaveTime: '08:00', arrivalDate: addDays(today, 9), arrivalTime: '18:00', reason: 'Going to home' } });
    check('Mess Reduction refuses the request: no deputy warden for that hostel and year', r.status === 400 && /no deputy warden/i.test(r.text), short(r));
    const after = (await q(`SELECT count(*)::int n FROM mr_reduction_form f JOIN mr_student_details s ON s.student_id = f.student_id WHERE s.register_no = $1`, [c.reg]))[0].n;
    check('No request was stored for that student', after === before, `${before} -> ${after}`);
    blockedTested = true;
    break;
  }
  check('A student in a scope without a deputy warden was found to test the block', blockedTested, blockedTested ? '' : (expectedDw.length ? 'no student with the test password in those scopes' : 'every scope has a deputy warden'));

  // ── 3. A request may not overlap an approved one ─────────────────────
  const approved = await q(`SELECT s.register_no AS reg, f.form_id, f.leave_date::text AS l, f.arrival_date::text AS a
    FROM mr_reduction_form f JOIN mr_student_details s ON s.student_id = f.student_id
    WHERE f.current_status = 'Approved' AND f.arrival_date > $1::date ORDER BY f.form_id`, [addDays(today, 1)]);
  let overlapTested = false;
  for (const f of approved) {
    const st = await mrStudent(f.reg);
    if (!st) continue;
    const leave = f.l > today ? f.l : today;
    r = await call(MR, 'POST', `/api/student-form/StudentForm/${st.sid}`, { token: st.token,
      body: { leaveDate: leave, leaveTime: '08:00', arrivalDate: addDays(f.a, 6), arrivalTime: '18:00', reason: 'Going to home' } });
    check(`A request overlapping approved request #${f.form_id} (${f.l} to ${f.a}) is refused`, r.status === 400 && /overlap/i.test(r.text), short(r));
    overlapTested = true;
    break;
  }
  check('A student with an approved future request was found to test the overlap rule', overlapTested, `${approved.length} approved future request(s)`);

  // ── 4. Expiry at the end of the leaving day ───────────────────────────
  let overdue = -1;
  for (let i = 0; i < 18; i++) {
    overdue = (await q(`SELECT count(*)::int n FROM mr_reduction_form WHERE current_status IN ('PendingDeputyWarden','PendingWarden','PendingOffice') AND is_active AND leave_date < $1::date`, [today]))[0].n;
    if (overdue === 0) break;
    await sleep(5000);
  }
  check('No request still waits after its leaving day (they expire within a minute)', overdue === 0, `${overdue} overdue`);
  const expired = await q(`SELECT f.form_id, f.is_active, s.register_no AS reg,
      EXISTS (SELECT 1 FROM mr_reduction_form_history h WHERE h.form_id = f.form_id AND h.to_status = 'Expired') AS has_history
    FROM mr_reduction_form f JOIN mr_student_details s ON s.student_id = f.student_id WHERE f.current_status = 'Expired'`);
  console.log(`      expired requests: ${expired.length}`);
  if (expired.length) {
    check('Expired requests are closed and recorded in their history', expired.every((e) => !e.is_active && e.has_history), JSON.stringify(expired.slice(0, 3)));
    await sleep(3000);
    // Only students with a GCES Hostel account can be told there (old Mess Reduction-only records cannot).
    const withAccount = (await q(`SELECT CAST(register_number AS text) AS reg FROM users WHERE CAST(register_number AS text) = ANY($1)`, [expired.map((e) => e.reg)])).map((x) => x.reg);
    const told = await q(`SELECT count(DISTINCT r.register_no)::int n FROM notification_messages m JOIN notification_recipients r ON r.message_id = m.id
      WHERE m.category = 'MESS_REDUCTION' AND m.body ILIKE '%expired%' AND r.register_no = ANY($1)`, [withAccount]);
    check('Each student with an expired request and a GCES Hostel account was told in the app', told[0].n === withAccount.length,
      `${told[0].n} of ${withAccount.length} (${expired.length - withAccount.length} without an account)`);
  }

  // ── 5. Staff notices go to the GCES Hostel app ────────────────────────
  // Run alone, nothing may have been sent yet: a student whose hostel and year have a deputy
  // warden sends a real request first.
  const staffNoticeCount = async () => (await q(`SELECT count(*)::int n FROM notification_messages WHERE category = 'MESS_REDUCTION_STAFF'`))[0].n;
  if ((await staffNoticeCount()) === 0) {
    let sent = false;
    for (const c of cands.filter((x) => !gapScopes.has(`${hostelName(x.gender)}, Year ${x.year}`))) {
      const active = (await q(`SELECT count(*)::int n FROM mr_reduction_form f JOIN mr_student_details s ON s.student_id = f.student_id WHERE s.register_no = $1 AND f.is_active`, [c.reg]))[0].n;
      if (active) continue;
      const st = await mrStudent(c.reg);
      if (!st) continue;
      await recordStudentRoom(c.reg, PW, '4102');
      r = await call(MR, 'POST', `/api/student-form/StudentForm/${st.sid}`, { token: st.token,
        body: { leaveDate: addDays(today, 2), leaveTime: '08:00', arrivalDate: addDays(today, 9), arrivalTime: '18:00', reason: 'Going to home' } });
      if (r.status === 200 || r.status === 201) { sent = true; console.log(`      ${c.reg} sent a request (${hostelName(c.gender)}, Year ${c.year})`); break; }
    }
    check('A student sends a request so its staff notice can be checked', sent);
    for (let i = 0; i < 10 && (await staffNoticeCount()) === 0; i++) await sleep(1000);
  }
  const mrStaff = await q(`SELECT m.id, m.deep_link, m.title, m.body,
      (SELECT count(*)::int FROM notification_recipients r WHERE r.message_id = m.id) AS n,
      (SELECT count(*)::int FROM notification_recipients r JOIN students s ON s.user_id = r.user_id WHERE r.message_id = m.id) AS students,
      (SELECT count(*)::int FROM notification_recipients r WHERE r.message_id = m.id AND NOT EXISTS (
          SELECT 1 FROM staff_app_roles x WHERE x.user_id = r.user_id AND x.app = 'MESS_REDUCTION' AND x.revoked_at IS NULL)) AS outsiders
    FROM notification_messages m WHERE m.category = 'MESS_REDUCTION_STAFF' ORDER BY m.id`);
  check('Mess Reduction staff notices reached the GCES Hostel app', mrStaff.length > 0, `${mrStaff.length} notice(s)`);
  check('They open the Mess Reduction website and go only to people holding a Mess Reduction responsibility',
    mrStaff.length > 0 && mrStaff.every((m) => m.deep_link === 'open_mess_reduction' && m.n > 0 && m.students === 0 && m.outsiders === 0),
    JSON.stringify(mrStaff.slice(-2)));

  // Outpass sends its staff notices with its own module and secret.
  process.env.HOSTEL_API_URL = GH;
  process.env.OUTPASS_SSO_SECRET = process.env.E2E_OP_SSO_SECRET || '';
  const opDir = process.env.OP_DIR || path.join(__dirname, '..', '..', '..', '..', 'GCES_Kaveri_Hostel', 'backend');
  const { sendStaffNotice } = require(path.join(opDir, 'utils', 'hostelStaffNotice.js'));
  const fa = (await q(`SELECT x.user_id FROM staff_app_roles x JOIN users u ON u.id = x.user_id WHERE x.app = 'OUTPASS' AND x.revoked_at IS NULL AND u.is_enabled ORDER BY x.user_id LIMIT 1`))[0];
  check('An Outpass staff member exists for the notice check', !!fa);
  if (fa) {
    const text = `E2E outpass staff notice ${Date.now()}`;
    const ok = await sendStaffNotice({ userIds: [fa.user_id], kind: 'E2E', title: 'Outpass', message: text, dedupeKey: 'e2e-' + text });
    const row = (await q(`SELECT m.category, m.deep_link, array_agg(r.user_id) AS users FROM notification_messages m JOIN notification_recipients r ON r.message_id = m.id WHERE m.body = $1 GROUP BY 1, 2`, [text]))[0];
    check('An Outpass staff notice is delivered to that person in the GCES Hostel app, opening Outpass',
      ok && row && row.category === 'OUTPASS_STAFF' && row.deep_link === 'open_outpass' && row.users.length === 1 && row.users[0] === fa.user_id, JSON.stringify(row));
    const body = JSON.stringify({ app: 'OUTPASS', userIds: [fa.user_id], kind: 'E2E', title: 'x', message: 'forged', dedupeKey: 'forged-' + Date.now() });
    const ts = String(Math.floor(Date.now() / 1000));
    const forged = crypto.createHmac('sha256', 'not-the-secret-'.repeat(3)).update(`GCES_STAFF_NOTICE_V1\n${ts}\n${body}`).digest('hex');
    r = await call(GH, 'POST', '/api/internal/staff-notice', { body: JSON.parse(body), headers: { 'X-Gces-App': 'OUTPASS', 'X-Gces-Timestamp': ts, 'X-Gces-Signature': forged } });
    check('A staff notice with a wrong signature is refused', r.status === 401, short(r));
    const student = (await q(`SELECT u.id FROM users u JOIN students s ON s.user_id = u.id LIMIT 1`))[0];
    const t2 = `E2E notice to a student ${Date.now()}`;
    await sendStaffNotice({ userIds: [student.id], kind: 'E2E', title: 'Outpass', message: t2, dedupeKey: 'e2e-' + t2 });
    const leaked = (await q(`SELECT count(*)::int n FROM notification_messages WHERE body = $1`, [t2]))[0].n;
    check('A staff notice is never delivered to a student account', leaked === 0, `${leaked}`);
  }

  // ── 6. Mess billing: extra items and the approval cut-off ─────────────
  const off = (await ghLogin('OFF001', 'Office@123')).json.token;
  const O = (extra = {}) => ({ token: off, headers: { 'X-Forwarded-For': clientIp('OFF001') }, ...extra });
  const [Y, M] = today.split('-').map(Number);
  const month = async () => (await call(GH, 'GET', `/api/office/mess-billing/${Y}/${M}`, O())).json.data;
  let v = await month();
  if (v.status !== 'DRAFT') {
    check(`${today.slice(0, 7)} is a draft for the billing checks`, false, v.status);
  } else {
    const c = v.config;
    const base = {
      grocery: c.grocery, rice: c.rice, vegetables: c.vegetables, milk: c.milk, gas: c.gas, miscellaneous: c.miscellaneous, breadJam: c.breadJam,
      guestIncome: c.guestIncome, workersSalary: c.workersSalary, approvedDailyRate: c.approvedDailyRate, approvedSalaryRate: c.approvedSalaryRate,
      commonReductionDates: c.commonReductionDates, tokenCharges: (c.tokenCharges || []).map((t) => ({ name: t.name, purchase: t.purchase, approvedRate: t.approvedRate })),
      messHalts: (c.messHalts || []).map((h) => ({ from: h.from, to: h.to, reason: h.reason, targets: h.targets }))
    };
    const savedExtras = (c.extraExpenses || []).map((x) => ({ label: x.label, amount: x.amount }));
    const before = v.totalExpense;
    r = await call(GH, 'PUT', `/api/office/mess-billing/${Y}/${M}/config`, O({ body: { ...base, version: v.version, extraExpenses: [...savedExtras, { label: 'E2E Pasta', amount: '1250.50' }] } }));
    check('The office adds an extra expense item ("E2E Pasta") to this month', r.status === 200, short(r));
    v = await month();
    const pasta = (v.config.extraExpenses || []).find((x) => x.label === 'E2E Pasta');
    check('The item is saved with the month', pasta && Number(pasta.amount) === 1250.5, JSON.stringify(v.config.extraExpenses));
    if (before != null) check('It is part of the total expense', Math.abs(Number(v.totalExpense) - Number(before) - 1250.5) < 0.001, `${before} -> ${v.totalExpense}`);
    r = await call(GH, 'PUT', `/api/office/mess-billing/${Y}/${M}/config`, O({ body: { ...base, version: v.version, extraExpenses: [{ label: 'Milk', amount: '10' }] } }));
    check('An extra item may not repeat a standard expense', r.status === 400 && /standard expense/i.test(r.text), short(r));
    r = await call(GH, 'PUT', `/api/office/mess-billing/${Y}/${M}/config`, O({ body: { ...base, version: v.version, extraExpenses: [{ label: 'Jam', amount: '1' }, { label: 'jam', amount: '2' }] } }));
    check('An extra item may not be listed twice', r.status === 400 && /twice/i.test(r.text), short(r));
    r = await call(GH, 'PUT', `/api/office/mess-billing/${Y}/${M}/config`, O({ body: { ...base, version: v.version, extraExpenses: savedExtras } }));
    check('The office removes the test item again', r.status === 200 && !((r.json.data.config.extraExpenses || []).some((x) => x.label === 'E2E Pasta')), short(r));
    v = await month();

    const first = `${Y}-${String(M).padStart(2, '0')}-01`;
    const last = addDays(addDays(first, 32).slice(0, 8) + '01', -1);
    const pending = (await q(`SELECT count(*)::int n FROM mr_reduction_form WHERE current_status IN ('PendingDeputyWarden','PendingWarden','PendingOffice')
      AND is_active AND NOT deleted_by_student AND leave_date <= $2::date AND COALESCE(arrival_date, leave_date) >= $1::date`, [first, last]))[0].n;
    const issue = v.issues.find((i) => i.code === 'REDUCTIONS_PENDING');
    if (pending > 0) {
      check('Waiting requests for the month block finalizing', issue && issue.severity === 'BLOCKING', JSON.stringify(issue));
      // Finalize itself is tested by the calculator tests: the current month is also refused for not having ended.
    } else {
      check('No waiting requests for the month, and no cut-off issue', !issue, JSON.stringify(issue));
    }
  }

  await db.end();
  summary();
})().catch((e) => { console.error(e); process.exitCode = 1; });
