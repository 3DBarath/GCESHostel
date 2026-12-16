// Mess halts for groups of students, the office's in-person verification before final
// approval, and Mess Reduction for students through the GCES Hostel app (GCESHostel
// server gateway), end to end.
//
// Everything goes through the real applications: GCESOffice's admission and billing APIs
// on the GCESHostel server, the app's /api/mess-reduction endpoints (the native screen's
// only backend), Mess Reduction's staff APIs (deputy warden, warden, office) and the
// student inbox. This script only reads the database.
//
// Expected bills are computed here independently from the raw tables (stays, students,
// token history, approved Mess Reduction forms, the halts this script defines) and then
// compared with the server's bills and dividing counts.
const lib = require('./lib');
const { GH, MR, check, summary, ghLogin, clientIp, sleep, testPhone } = lib;
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const { spawnSync } = require('child_process');
const PW = 'Own@Pass123';
const EV = path.join(lib.EVIDENCE, 'mr_app_halts');
fs.mkdirSync(EV, { recursive: true });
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
const addDays = (iso, n) => { const d = new Date(iso + 'T00:00:00Z'); d.setUTCDate(d.getUTCDate() + n); return d.toISOString().slice(0, 10); };
const range = (a, b) => { const out = []; for (let d = a; d <= b; d = addDays(d, 1)) out.push(d); return out; };
const short = (r) => `${r.status} ${String(r.text).slice(0, 220)}`;

// New students for this scenario: every department, years 1 to 4, both hostels.
const NEW = [
  { reg: '830127103401', dept: 'CIVIL', year: 1, gender: 'MALE', name: 'E2E Halt Arjun' },
  { reg: '830126106451', dept: 'ECE', year: 2, gender: 'FEMALE', name: 'E2E App Bhavana' },
  { reg: '830126105401', dept: 'EEE', year: 2, gender: 'MALE', name: 'E2E App Charan' },
  { reg: '830127104451', dept: 'CSE', year: 1, gender: 'FEMALE', name: 'E2E App Divya' },
  { reg: '830124114401', dept: 'MECH', year: 4, gender: 'MALE', name: 'E2E Halt Elango' },
  { reg: '830124103451', dept: 'CIVIL', year: 4, gender: 'FEMALE', name: 'E2E Halt Fathima' }
];

(async () => {
  await db.connect();
  const mrSecret = process.env.E2E_MR_SSO_SECRET || '';
  let r = await ghLogin('OFF001', 'Office@123');
  const off = r.json.token;
  const O = (extra = {}) => as('OFF001', off, extra);
  r = await ghLogin('DEV001', 'DevAdmin@123');
  const dev = r.json.token;
  const D = (extra = {}) => as('DEV001', dev, extra);

  // ── 1. Students ───────────────────────────────────────────────────────
  for (const n of NEW) {
    if ((await q(`select 1 from users where register_number=$1::bigint`, [n.reg])).length) continue;
    r = await call(GH, 'POST', '/api/admin/manage/add-single', D({ body: { id: n.reg, name: '', dept: n.dept, year: n.year, gender: n.gender, admissionCategory: 'NEW', joinedOn: '2026-12-01', admissionNote: 'E2E halts' } }));
    check(`Office adds ${n.reg} (${n.dept} year ${n.year}, ${n.gender})`, r.status === 200, short(r));
  }
  const tokens = {};
  for (const n of NEW) {
    const first = await ghLogin(n.reg, n.reg);
    if (first.json && first.json.token) {
      r = await call(GH, 'POST', '/api/auth/onboarding/complete', as(n.reg, first.json.token, { body: { name: n.name, gender: n.gender, email: `${n.reg}@test.local`, newPassword: PW, confirmPassword: PW, phoneNumber: testPhone(`${n.reg}@test.local`) } }));
      check(`${n.reg} completes first-time setup in the app`, r.status === 200, short(r));
    }
    const l = await ghLogin(n.reg, PW);
    tokens[n.reg] = l.json && l.json.token;
    if (!tokens[n.reg]) check(`${n.reg} signs in to the app`, false, short(l));
    r = await call(GH, 'GET', '/api/student/room', as(n.reg, tokens[n.reg]));
    if (!(r.json && r.json.data && r.json.data.roomNumber)) {
      r = await call(GH, 'PUT', '/api/student/room', as(n.reg, tokens[n.reg], { body: { roomNumber: '214' } }));
      check(`${n.reg} records the room number (the app asks before anything else)`, r.status === 200, short(r));
    }
  }
  const S = (reg, extra = {}) => as(reg, tokens[reg], extra);
  const population = await q(`select s.dept, s.year, s.gender, count(*)::int n from students s join users u on u.id=s.user_id group by 1,2,3 order by 1,2,3`);
  const total = population.reduce((a, p) => a + p.n, 0);
  check(`Sample population: ${total} students over ${new Set(population.map((p) => p.dept)).size} departments, years ${[...new Set(population.map((p) => p.year))].sort().join('/')}, both hostels`,
    total >= 20 && new Set(population.map((p) => p.dept)).size >= 5 && new Set(population.map((p) => p.gender)).size === 2 && population.some((p) => p.year === 4),
    population.map((p) => `${p.dept}${p.year}${p.gender[0]}:${p.n}`).join(' '));
  fs.writeFileSync(`${EV}/population.json`, JSON.stringify(population, null, 2));

  // ── 2. The app's Mess Reduction (gateway), security first ─────────────
  r = await call(GH, 'GET', '/api/mess-reduction/overview');
  check('Without a session the app endpoints are refused', r.status === 401 || r.status === 403, short(r));
  r = await call(GH, 'GET', '/api/mess-reduction/overview', O());
  check('Staff sessions cannot use the student endpoints', r.status === 403, short(r));
  const A = '830126106451'; const B = '830126105401'; const C = '830127104451'; const E = '830127103401';
  r = await call(GH, 'GET', '/api/mess-reduction/overview', S(A));
  const ovA = r.json && r.json.data;
  check('A student opens Mess Reduction with the app session only (no second sign-in)', r.status === 200 && ovA && ovA.student && ovA.limits, short(r));
  check('First time: the app is told to collect the phone number', ovA && ovA.onboardingRequired === true, JSON.stringify(ovA && { onboardingRequired: ovA.onboardingRequired }));
  check('The holiday deduction shown comes from the central setting', ovA && ovA.holidayDeductionDays === Number((await q(`select setting_value v from mr_system_settings where setting_key='HOLIDAY_DEDUCTION_DAYS'`))[0]?.v ?? 3), JSON.stringify(ovA && ovA.holidayDeductionDays));
  fs.writeFileSync(`${EV}/overview_first.json`, JSON.stringify(ovA || null, null, 2));
  // Year and room are not on the form: Mess Reduction takes them from the hostel records.
  const form = (leave, arrive, reason) => ({ leaveDate: leave, leaveTime: '08:00', arrivalDate: arrive, arrivalTime: '18:00', reason, additionalRemarks: 'Submitted from the app (E2E)' });
  // The request dates below were written for a run on 14 Dec. Mess Reduction refuses a leaving day
  // before today, so they move forward together until the first one is tomorrow (hostel time).
  const tomorrowIst = (() => { const d = new Date(Date.now() + 5.5 * 3600 * 1000); d.setUTCDate(d.getUTCDate() + 1); return d.toISOString().slice(0, 10); })();
  const SHIFT = Math.max(0, Math.round((Date.parse(tomorrowIst) - Date.parse('2026-12-15')) / 86400000));
  const dd = (iso) => { const d = new Date(iso + 'T00:00:00Z'); d.setUTCDate(d.getUTCDate() + SHIFT); return d.toISOString().slice(0, 10); };
  // Note: like the web (its sign-in dialog), the app asks for the phone number before anything else;
  // the Mess Reduction server itself does not refuse requests without it (existing behaviour, reported).
  // Student E is left for the device walk-through (first-time setup on the phone).
  for (const reg of [A, B, C]) {
    r = await call(GH, 'POST', '/api/mess-reduction/profile', S(reg, { body: { phoneNo: '98765' + reg.slice(-5), rollNo: reg.slice(4, 6) + 'X' + reg.slice(-3) } }));
    check(`${reg} completes Mess Reduction setup in the app`, r.status === 200, short(r));
  }
  r = await call(GH, 'GET', '/api/mess-reduction/overview', S(A));
  check('After setup the app is no longer asked for it', r.status === 200 && r.json.data.onboardingRequired === false, short(r));
  const hostelA = r.json && r.json.data && r.json.data.student && r.json.data.student.hostel;
  check('The form shows department, year and room from the hostel records (ECE, year 2, room 214)',
    hostelA && hostelA.department === 'ECE' && hostelA.year === 2 && hostelA.roomNo === '214' && hostelA.blockedReason === null, JSON.stringify(hostelA));

  // Validation stays in Mess Reduction and its message reaches the app unchanged.
  r = await call(GH, 'POST', '/api/mess-reduction/requests', S(A, { body: form(dd('2026-12-22'), dd('2026-12-15'), 'E2E: wrong order') }));
  check('Arrival before leaving is refused with Mess Reduction\'s message', r.status === 400 && r.json && r.json.message && !/Internal/i.test(r.json.message), short(r));
  // An old app that still sends a year and room cannot change them.
  r = await call(GH, 'POST', '/api/mess-reduction/requests', S(A, { body: { ...form(dd('2026-12-15'), dd('2026-12-22'), 'E2E: going home for a family function'), year: 4, roomNo: 999 } }));
  check(`Student A (ECE year 2) submits ${dd('2026-12-15')} to ${dd('2026-12-22')} from the app`, r.status === 200 && r.json.data && r.json.data.formId, short(r));
  const fA = r.json.data && r.json.data.formId;
  r = await call(GH, 'POST', '/api/mess-reduction/requests', S(A, { body: form(dd('2026-12-26'), dd('2026-12-30'), 'E2E: second while one is open') }));
  check('A second request while one is open is refused (existing rule)', r.status >= 400 && r.status < 500, short(r));
  r = await call(GH, 'GET', `/api/mess-reduction/requests/${fA}`, S(A));
  check('The app shows the request with its stage and history', r.status === 200 && r.json.data.tracking.currentStatus === 'PendingDeputyWarden' && Array.isArray(r.json.data.history), short(r));
  r = await call(GH, 'GET', `/api/mess-reduction/requests/${fA}`, S(B));
  check('Another student cannot read that request through the app', r.status >= 400 && r.status < 500, short(r));
  const stored = (await q(`select f.form_id, f.current_status s, f.total_holidays n, f.holiday_deduction_days k, f.year y, f.room_no room, f.leave_date::text l, f.to_date::text t, f.arrival_date::text a, trim(d.register_no) reg from mr_reduction_form f join mr_student_details d on d.student_id=f.student_id where f.form_id=$1`, [fA]))[0];
  check('The request is stored by Mess Reduction for the signed-in student only, with its own rule (days between leaving and arrival minus the deduction)', stored && stored.reg === A && stored.s === 'PendingDeputyWarden' && Number(stored.n) === lib.mrReducedDates(stored).length && stored.k !== null, JSON.stringify(stored));
  check('The stored year and room are the hostel record (2, 214), not what was sent (4, 999)', stored && stored.y === 2 && stored.room === '214', JSON.stringify(stored));

  // Delete (withdraw) from the app.
  r = await call(GH, 'POST', '/api/mess-reduction/requests', S(B, { body: form(dd('2026-12-16'), dd('2026-12-21'), 'E2E: plan changed later') }));
  const fB0 = r.json.data && r.json.data.formId;
  check('Student B submits from the app', r.status === 200 && fB0, short(r));
  r = await call(GH, 'DELETE', `/api/mess-reduction/requests/${fB0}`, S(B));
  check('Student B withdraws it from the app', r.status === 200, short(r));
  const delB = (await q(`select deleted_by_student d from mr_reduction_form where form_id=$1`, [fB0]))[0];
  check('Mess Reduction keeps the withdrawn request, marked as withdrawn by the student', !delB || delB.d === true, JSON.stringify(delB));

  // ── 3. Approval chain with a rejection and a resubmission ─────────────
  const staffTok = {};
  const staff = async (who, role) => {
    const k = `${who}:${role || ''}`;
    if (!staffTok[k]) staffTok[k] = (await call(MR, 'POST', '/api/staff/login', { body: { userName: who, password: PW, ...(role ? { role } : {}) } })).json.token;
    return staffTok[k];
  };
  const dwFor = async (reg) => {
    const s = (await q(`select s.gender, s.year from students s join users u on u.id=s.user_id where u.register_number=$1::bigint`, [reg]))[0];
    return (await q(`select user_id from staff_app_roles where app='MESS_REDUCTION' and role='DEPUTY_WARDEN' and revoked_at is null and gender=$1 and year=$2`, [s.gender, s.year]))[0]?.user_id;
  };
  const dwA = await dwFor(A);
  r = await call(MR, 'PATCH', `/api/hostelStaff/staff/deputyWarden/${fA}/reject`, { token: await staff(dwA), body: { rejectReason: 'Add your return train details in the remarks (E2E)' } });
  check(`${dwA} (deputy warden for the student's group) rejects A with a reason`, r.status === 200, short(r));
  r = await call(GH, 'GET', `/api/mess-reduction/requests/${fA}`, S(A));
  check('The app shows the rejection', r.status === 200 && /Rejected/.test(r.json.data.tracking.currentStatus), short(r));
  r = await call(GH, 'POST', `/api/mess-reduction/requests/${fA}/resubmit`, S(A, { body: { ...form(dd('2026-12-15'), dd('2026-12-22'), 'E2E: going home for a family function'), additionalRemarks: 'Train 12676, back 22 Dec evening' } }));
  check('Student A resubmits from the app', r.status === 200, short(r));
  for (const [who, role, stage] of [[dwA, null, 'deputyWarden'], ['WD01', 'Warden', 'warden']]) {
    r = await call(MR, 'PATCH', `/api/hostelStaff/staff/${stage}/${fA}?action=Approve`, { token: await staff(who, role) });
    check(`${who} approves A at the ${stage} stage`, r.status === 200, short(r));
  }

  // ── 4. The student is told to visit the office (before final approval) ─
  const inboxOf = async (reg) => (await call(GH, 'GET', '/api/me/notifications?size=50', S(reg))).json?.data?.items || [];
  let visit = null;
  for (let i = 0; i < 20 && !visit; i++) {
    visit = (await inboxOf(A)).find((n) => n.category === 'MESS_REDUCTION' && /Visit the hostel office/i.test(n.body + n.title));
    if (!visit) await sleep(500);
  }
  check('Student A gets an inbox notice in the app to visit the office with the latest mess bill receipt', !!visit && /receipt/i.test(visit.body) && visit.deepLink === 'mess_reduction', JSON.stringify(visit));
  const stA = (await q(`select current_status s from mr_reduction_form where form_id=$1`, [fA]))[0];
  check('The notice arrives while the request is still waiting for the office', stA.s === 'PendingOffice', stA.s);
  r = await call(GH, 'GET', `/api/mess-reduction/requests/${fA}`, S(A));
  check('The app shows the office stage', r.status === 200 && r.json.data.tracking.currentStatus === 'PendingOffice', short(r));

  // The notice endpoint only accepts Mess Reduction's signature.
  const noticeBody = JSON.stringify({ registerNo: A, kind: 'UPDATE', title: 'Forged', message: 'Forged notice', formId: fA });
  const sign = (ts, body) => crypto.createHmac('sha256', mrSecret).update(`MR_STUDENT_NOTICE_V1\n${ts}\n${body}`).digest('hex');
  const now = () => String(Math.floor(Date.now() / 1000));
  const notice = (ts, sig, body = noticeBody) => call(GH, 'POST', '/api/internal/mess-reduction/student-notice', { body: JSON.parse(body), headers: { 'X-Gces-Timestamp': ts, 'X-Gces-Signature': sig } });
  r = await notice(now(), 'deadbeef');
  check('An unsigned or wrongly signed student notice is refused', r.status === 401, short(r));
  const old = String(Math.floor(Date.now() / 1000) - 600);
  r = await notice(old, sign(old, noticeBody));
  check('An old (replayed) signed notice is refused', r.status === 401, short(r));
  const valid = JSON.stringify({ registerNo: A, kind: 'E2E_PROBE', title: 'Mess Reduction', message: 'Signed probe from the test', formId: fA });
  const t1 = now();
  r = await notice(t1, sign(t1, valid), valid);
  const t2 = now();
  const r2 = await notice(t2, sign(t2, valid), valid);
  const probes = (await inboxOf(A)).filter((n) => n.body === 'Signed probe from the test').length;
  check('A correctly signed notice is delivered once, even when sent twice', r.status === 200 && r2.status === 200 && probes === 1, `${short(r)} | ${probes}`);

  // ── 5. Office: in-person verification gates final approval ───────────
  const of = await staff('OF02', 'Office');
  r = await call(MR, 'PATCH', `/api/hostelStaff/staff/office/${fA}?action=Approve`, { token: of });
  check('The office cannot approve before recording the in-person verification', r.status === 400 && /verif/i.test(r.text), short(r));
  r = await call(MR, 'GET', `/api/hostelStaff/staff/office/${fA}/latest-bill`, { token: of });
  check('The office sees the latest finalized bill for comparison; payment is never assumed', r.status === 200 && r.json.paymentRecorded === false && r.json.registerNo === A, short(r));
  r = await call(MR, 'GET', `/api/hostelStaff/staff/office/${fA}/latest-bill`, { token: await staff('WD01', 'Warden') });
  check('The warden cannot use the office verification tools', r.status === 403, short(r));
  r = await call(MR, 'PUT', `/api/hostelStaff/staff/office/${fA}/verification`, { token: of, body: { visitedInPerson: true, duesCleared: true, receiptVerified: true, receiptNumber: '  ' } });
  check('Verifying the receipt without its number is refused', r.status === 400, short(r));
  r = await call(MR, 'PUT', `/api/hostelStaff/staff/office/${fA}/verification`, { token: of, body: { visitedInPerson: true, duesCleared: false, receiptVerified: false, note: 'Came without the receipt' } });
  check('A partial check (visited, dues not cleared) is recorded', r.status === 200 && r.json.officeVerified === false, short(r));
  r = await call(MR, 'PATCH', `/api/hostelStaff/staff/office/${fA}?action=Approve`, { token: of });
  check('Approval is still refused after a partial check', r.status === 400, short(r));
  r = await lib.mrOfficeVerify(of, fA, 'MB-2026-11-0457');
  check('The office records the full check with the receipt number', r.status === 200 && r.json.officeVerified === true && r.json.receiptNumber === 'MB-2026-11-0457' && /OF02/.test(r.json.verifiedBy || ''), short(r));
  r = await call(GH, 'GET', `/api/mess-reduction/overview`, S(A));
  const formInApp = JSON.stringify(r.json && r.json.data && r.json.data.student);
  check('The app sees that the office has verified the visit', /"officeVerified":true/.test(formInApp), formInApp.slice(0, 200));
  r = await call(MR, 'PATCH', `/api/hostelStaff/staff/office/${fA}?action=Approve`, { token: of });
  check('The office gives final approval after the check', r.status === 200, short(r));
  const hist = await q(`select event_type, comment, performed_by from mr_reduction_form_history where form_id=$1 order by id`, [fA]).catch(() => []);
  check('The history records who verified, the receipt and the final approval', hist.some((h) => /verification/i.test(`${h.event_type} ${h.comment}`) && /MB-2026-11-0457/.test(h.comment || '')), JSON.stringify(hist.slice(-3)));
  let approvedNotice = null;
  for (let i = 0; i < 20 && !approvedNotice; i++) {
    approvedNotice = (await inboxOf(A)).find((n) => n.category === 'MESS_REDUCTION' && /approv/i.test(n.body) && !/Visit the hostel office/i.test(n.body));
    if (!approvedNotice) await sleep(500);
  }
  check('The student is told in the app that the request is approved', !!approvedNotice, JSON.stringify((await inboxOf(A)).filter((n) => n.category === 'MESS_REDUCTION').map((n) => n.body.slice(0, 80))));

  // Bulk office approval is refused while any selected request is unverified.
  const bulkForms = [];
  for (const [reg, leave, arrive] of [[B, dd('2026-12-26'), dd('2026-12-31')], [C, dd('2026-12-20'), dd('2026-12-25')]]) {
    r = await call(GH, 'POST', '/api/mess-reduction/requests', S(reg, { body: { ...form(leave, arrive, 'E2E: going home'), year: NEW.find((n) => n.reg === reg).year } }));
    check(`${reg} submits ${leave} to ${arrive} from the app`, r.status === 200, short(r));
    const id = r.json.data && r.json.data.formId; bulkForms.push(id);
    const dw = await dwFor(reg);
    for (const [who, role, stage] of [[dw, null, 'deputyWarden'], ['WD01', 'Warden', 'warden']]) {
      r = await call(MR, 'PATCH', `/api/hostelStaff/staff/${stage}/${id}?action=Approve`, { token: await staff(who, role) });
      check(`${who} approves ${reg} at the ${stage} stage`, r.status === 200, short(r));
    }
  }
  await lib.mrOfficeVerify(of, bulkForms[0]);
  r = await call(MR, 'PATCH', '/api/hostelStaff/staff/office/bulk?action=Approve', { token: of, body: bulkForms });
  const still = await q(`select form_id, current_status s from mr_reduction_form where form_id = any($1)`, [bulkForms]);
  check('Bulk office approval is refused, naming the unverified request, and approves nothing', r.status === 400 && r.text.includes(String(bulkForms[1])) && still.every((x) => x.s === 'PendingOffice'), `${short(r)} ${JSON.stringify(still)}`);
  await lib.mrOfficeVerify(of, bulkForms[1]);
  r = await call(MR, 'PATCH', '/api/hostelStaff/staff/office/bulk?action=Approve', { token: of, body: bulkForms });
  check('Bulk approval succeeds once every request is verified', r.status === 200, short(r));
  // The staff web's own queues still answer for every position.
  for (const [who, role, stage] of [[dwA, null, 'deputyWarden'], ['WD01', 'Warden', 'warden'], ['OF02', 'Office', 'office']]) {
    r = await call(MR, 'GET', `/api/hostelStaff/staff/${stage}`, { token: await staff(who, role) });
    check(`The staff web queue for ${stage} still works`, r.status === 200 && Array.isArray(r.json), short(r));
  }
  r = await call(MR, 'GET', '/api/hostelStaff/staff/office/report-data', { token: of });
  check('The Mess Reduction office report still works', r.status === 200, short(r));

  // Extra-submission request goes through the app to the office queue.
  r = await call(GH, 'POST', '/api/mess-reduction/extra-submission', S(C, { body: { reason: 'Need one more request today (E2E)' } }));
  check('The extra-submission request is answered by Mess Reduction\'s own rule', r.status === 200 || (r.status >= 400 && r.status < 500 && r.json && r.json.message), short(r));

  // ── 6. Mess halts on the December bill ────────────────────────────────
  const month = async (y, m) => (await call(GH, 'GET', `/api/office/mess-billing/${y}/${m}`, O())).json.data;
  let dec = await month(2026, 12);
  check('December is a draft (halts can be entered)', dec.status !== 'FINALIZED', dec.status);
  const c0 = dec.config;
  const base = {
    version: dec.version, grocery: c0.grocery, rice: c0.rice, vegetables: c0.vegetables, milk: c0.milk, gas: c0.gas,
    miscellaneous: c0.miscellaneous, breadJam: c0.breadJam, guestIncome: c0.guestIncome, workersSalary: c0.workersSalary,
    approvedDailyRate: c0.approvedDailyRate, approvedSalaryRate: c0.approvedSalaryRate,
    commonReductionDates: c0.commonReductionDates, tokenCharges: c0.tokenCharges.map((t) => ({ name: t.name, purchase: t.purchase, approvedRate: t.approvedRate }))
  };
  const save = (halts, version) => call(GH, 'PUT', '/api/office/mess-billing/2026/12/config', O({ body: { ...base, version: version ?? dec.version, messHalts: halts } }));
  const HALTS = [
    { from: '2026-12-14', to: '2026-12-15', reason: 'CIVIL department industrial visit', targets: [{ dept: 'CIVIL' }] },
    { from: '2026-12-28', to: '2026-12-29', reason: 'First years on study tour', targets: [{ year: 1 }] },
    { from: '2026-12-17', to: '2026-12-19', reason: 'ECE and EEE second years symposium', targets: [{ dept: 'ECE', year: 2 }, { dept: 'EEE', year: 2 }] },
    { from: '2026-12-30', to: '2026-12-31', reason: 'Kaveri hostel maintenance', targets: [{ hostel: 'KAVERI' }] },
    { from: '2026-12-24', to: '2026-12-25', reason: 'Mess closed for Christmas', targets: [] }
  ];
  for (const [label, bad] of [
    ['a halt that runs into January', [{ ...HALTS[0], to: '2027-01-02' }]],
    ['an unknown department', [{ ...HALTS[0], targets: [{ dept: 'AERO' }] }]],
    ['year 9', [{ ...HALTS[0], targets: [{ year: 9 }] }]],
    ['an unknown hostel', [{ ...HALTS[0], targets: [{ hostel: 'NILGIRI' }] }]],
    ['a reason that is too short', [{ ...HALTS[0], reason: 'x' }]],
    ['the last day before the first', [{ ...HALTS[0], from: '2026-12-15', to: '2026-12-14' }]],
    ['the same halt twice', [HALTS[0], HALTS[0]]]
  ]) {
    r = await save(bad);
    check(`A halt with ${label} is refused and nothing is saved`, r.status === 400, short(r));
  }
  const unchanged = (await q(`select mess_halts::text h from mess_bill_periods where bill_year=2026 and bill_month=12`))[0];
  check('Refused saves left December unchanged', !unchanged || unchanged.h === '[]', unchanged && unchanged.h);
  r = await save(HALTS);
  check('The office saves five halts: department, year, department and year, hostel, all students', r.status === 200, short(r));
  dec = r.json.data;
  r = await save(HALTS, dec.version - 1);
  check('A save from an out-of-date screen is refused (no lost update)', r.status === 409, short(r));
  const auditRow = (await q(`select a.detail::text d, a.actor_id from mess_bill_audit a join mess_bill_periods p on p.id=a.period_id where p.bill_year=2026 and p.bill_month=12 and a.action='CONFIG_UPDATED' order by a.id desc limit 1`).catch(() => []))[0];
  check('The change is in the billing audit with the office user', auditRow && /messHalts/.test(auditRow.d) && auditRow.actor_id === 'OFF001', JSON.stringify(auditRow).slice(0, 200));
  r = await call(GH, 'PUT', '/api/office/mess-billing/2026/11/config', O({ body: { ...base, messHalts: [{ from: '2026-11-10', to: '2026-11-11', reason: 'Trying to change a finalized month', targets: [] }] } }));
  check('Halts cannot be added to a finalized month (November)', r.status >= 400 && r.status < 500, short(r));
  check('The view lists each halt with who it applies to', dec.config.messHalts.length === 5 && dec.config.messHalts[2].appliesTo.includes('ECE') && dec.config.messHalts[3].appliesTo.length > 0,
    dec.config.messHalts.map((h) => `${h.from}..${h.to} ${h.appliesTo} (${h.students})`).join(' | '));

  // Independent calculation from the raw tables.
  const days = range('2026-12-01', '2026-12-31');
  const globalCommon = new Set(dec.config.commonReductionDates);
  const active = await q(`select cast(u.register_number as text) reg, u.id, s.dept, s.year, s.gender from students s join users u on u.id=s.user_id`);
  const stays = await q(`select register_no reg, student_id::text sid, dept, study_year yr, gender, joined_on::text j,
                         coalesce(last_day, case when exit_processed_at is null then planned_last_day end)::text l from student_hostel_stays order by id`);
  const who = {};
  for (const st of stays) who[st.reg] = { dept: st.dept, year: st.yr, gender: st.gender };
  for (const a of active) who[a.reg] = { dept: a.dept, year: a.year, gender: a.gender };
  const hostelOf = (g) => (g === 'MALE' ? 'POTHIGAI' : g === 'FEMALE' ? 'KAVERI' : null);
  const matches = (t, s) => (!t.hostel || hostelOf(s.gender) === t.hostel) && (!t.dept || String(t.dept).toUpperCase() === String(s.dept || '').trim().toUpperCase()) && (!t.year || t.year === s.year);
  const haltDates = (s) => new Set(HALTS.filter((h) => !h.targets.length || h.targets.some((t) => matches(t, s))).flatMap((h) => range(h.from, h.to)));
  const forms = await q(`select trim(d.register_no) reg, f.leave_date::text l, f.to_date::text t, f.arrival_date::text a, f.total_holidays n, f.holiday_deduction_days k
                         from mr_reduction_form f join mr_student_details d on d.student_id=f.student_id
                         where f.deleted_by_student=false and f.current_status='Approved' and f.leave_date <= '2026-12-31' and coalesce(f.to_date, f.arrival_date) >= '2026-12-01'`);
  const idToReg = {};
  for (const st of stays) idToReg[st.sid] = st.reg;
  for (const a of active) idToReg[a.id] = a.reg;
  const toks = await q(`select student_id, token_name, date::text d from student_token_history where date between '2026-12-01' and '2026-12-31'`);
  const lines = Object.fromEntries(dec.lines.map((l) => [l.registerNo, l]));
  const bad = []; const exp = {};
  for (const reg of Object.keys(lines)) {
    const periods = stays.filter((s) => s.reg === reg).map((s) => [s.j, s.l]);
    const inStay = new Set(days.filter((d) => periods.some(([a, b]) => (!a || d >= a) && (!b || d <= b))));
    const common = new Set([...globalCommon, ...haltDates(who[reg] || {})]);
    const reduced = new Set();
    for (const fm of forms.filter((x) => x.reg === reg)) {
      lib.mrReducedDates(fm).forEach((d) => { if (inStay.has(d)) reduced.add(d); });
    }
    const firstIn = [...inStay].sort()[0];
    const c = { adm: 0, com: 0, red: 0, mess: 0 };
    for (const d of days) {
      if (common.has(d)) c.com++;
      else if (!inStay.has(d) && (!firstIn || d < firstIn)) c.adm++;
      else if (!inStay.has(d) || reduced.has(d)) c.red++;
      else c.mess++;
    }
    let tk = 0;
    for (const t of toks) if (idToReg[t.student_id] === reg && inStay.has(t.d)) tk++;
    exp[reg] = { ...c, tk };
    const l = lines[reg];
    const got = { adm: l.admissionDays, com: l.commonDays, red: l.reductionDays, mess: l.messDays, tk: l.tokens.reduce((s, t) => s + (t.count || 0), 0) };
    if (JSON.stringify(got) !== JSON.stringify(exp[reg])) bad.push(`${reg}: got ${JSON.stringify(got)} expected ${JSON.stringify(exp[reg])}`);
  }
  const studentsOnBill = Object.keys(lines).length;
  check(`Every student's admission, common, reduced and mess days match the independent calculation with halts (${studentsOnBill} students)`, !bad.length, bad.slice(0, 10).join(' | '));
  const messSum = Object.values(exp).reduce((s, e) => s + e.mess, 0);
  check(`The daily-rate divisor is the sum of mess days after halts (${messSum})`, dec.rates.daily.divisor === messSum, `${dec.rates.daily.divisor} vs ${messSum}`);
  const salaryN = Object.values(exp).filter((e) => e.mess > 0).length;
  check(`The salary divisor counts students with at least one mess day (${salaryN})`, dec.rates.salary.divisor === salaryN, `${dec.rates.salary.divisor} vs ${salaryN}`);
  const perHalt = HALTS.map((h) => Object.keys(lines).filter((reg) => !h.targets.length || h.targets.some((t) => matches(t, who[reg] || {}))).length);
  check('Each halt reports how many billed students it applies to', JSON.stringify(dec.config.messHalts.map((h) => h.students)) === JSON.stringify(perHalt), `${dec.config.messHalts.map((h) => h.students)} vs ${perHalt}`);
  const dbCheck = (await q(`select (select jsonb_array_length(mess_halts) from mess_bill_periods where bill_year=2026 and bill_month=12) n`))[0];
  check('PostgreSQL holds the five halts on the December period', Number(dbCheck.n) === 5, JSON.stringify(dbCheck));

  // Specific students.
  const L = (reg) => lines[reg];
  const commonCount = (extra) => new Set([...globalCommon, ...extra]).size;
  const fat = L('830124103451'); // CIVIL year 4, Kaveri: CIVIL halt + Kaveri halt + all
  check('A CIVIL year 4 student in Kaveri gets the CIVIL, Kaveri and all-student halts (not the first-year one)',
    fat && fat.commonDays === commonCount([...range('2026-12-14', '2026-12-15'), ...range('2026-12-30', '2026-12-31'), ...range('2026-12-24', '2026-12-25')]) && fat.haltsApplied.join() === '0,3,4',
    JSON.stringify(fat && { com: fat.commonDays, halts: fat.haltsApplied }));
  const arj = L('830127103401'); // CIVIL year 1 male: CIVIL + year 1 + all
  check('A CIVIL first year in Pothigai gets the CIVIL, first-year and all-student halts', arj && arj.haltsApplied.join() === '0,1,4', JSON.stringify(arj && arj.haltsApplied));
  const ela = L('830124114401'); // MECH year 4 male: only the all-student halt
  check('A MECH final year gets only the all-student halt', ela && ela.haltsApplied.join() === '4', JSON.stringify(ela && ela.haltsApplied));
  const bha = L(A); // ECE year 2 female: ECE/EEE yr2 + Kaveri + all; overlaps her approved leave
  const redA = lib.mrReducedDates(forms.find((f) => f.reg === A));
  const haltA = new Set([...range('2026-12-17', '2026-12-19'), ...range('2026-12-24', '2026-12-25'), ...range('2026-12-30', '2026-12-31')]);
  const overlapA = redA.filter((d) => haltA.has(d) || globalCommon.has(d));
  check(`Student A's approved leave overlapping the symposium halt is counted once (${overlapA.length} overlapping days are common, not also reduced)`,
    bha && bha.haltsApplied.join() === '2,3,4' && bha.reductionDays === redA.length - overlapA.length && overlapA.length > 0,
    JSON.stringify(bha && { red: bha.reductionDays, com: bha.commonDays, reducedDays: redA, overlap: overlapA }));
  check('No student has more than the month\'s days', dec.lines.every((l) => l.admissionDays + l.commonDays + l.reductionDays + l.messDays === 31));
  check('Students outside every targeted group keep only the all-student halt', dec.lines.filter((l) => l.haltsApplied.join() === '4').length > 0);

  // ── 7. Reports carry the halts ────────────────────────────────────────
  const py = (code, file) => spawnSync('python', ['-I', '-c', code, file], { encoding: 'utf8' });
  for (const h of ['POTHIGAI', 'KAVERI']) {
    for (const kind of ['pdf', 'xlsx']) {
      const res = await fetch(`${GH}/api/office/mess-billing/2026/12/report.${kind}?hostel=${h}`, { headers: { Authorization: `Bearer ${off}`, 'X-Forwarded-For': clientIp('OFF001') } });
      const buf = Buffer.from(await res.arrayBuffer());
      const file = path.join(EV, `dec_${h}.${kind}`);
      fs.writeFileSync(file, buf);
      const text = kind === 'pdf'
        ? spawnSync('pdftotext', ['-layout', file, '-'], { encoding: 'utf8' }).stdout
        : py('import sys,zipfile\nz=zipfile.ZipFile(sys.argv[1])\nprint("\\n".join(z.read(n).decode("utf8","ignore") for n in z.namelist() if n.startswith("xl/")))', file).stdout;
      const want = h === 'KAVERI' ? /Kaveri|KAVERI/ : /CIVIL/;
      check(`December ${h} ${kind.toUpperCase()} report shows the mess halts note`, res.status === 200 && /Mess halts/.test(text || '') && want.test(text || '') && /Christmas/.test(text || ''), `${res.status} ${buf.length} bytes ${(text || '').match(/Mess halts[^\n]{0,160}/)?.[0] || 'no note'}`);
    }
  }

  // ── 8. Finalized months untouched ─────────────────────────────────────
  const nov = await month(2026, 11);
  check('November stays finalized with no changes since finalization after the December halts', nov.status === 'FINALIZED' && nov.changesSinceFinalization.length === 0, `${nov.status} ${nov.changesSinceFinalization.length}`);

  fs.writeFileSync(`${EV}/dec_view.json`, JSON.stringify(dec, null, 2));
  fs.writeFileSync(`${EV}/dec_expected.json`, JSON.stringify(exp, null, 2));
  await db.end();
  summary();
})().catch(async (e) => { console.error(e); process.exitCode = 1; try { await db.end(); } catch {} });
