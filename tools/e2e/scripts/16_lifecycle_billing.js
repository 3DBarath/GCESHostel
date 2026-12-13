// Student admission, exit and membership-based mess billing, end to end.
//
// Everything goes through the real applications: GCESOffice's APIs on the
// GCESHostel server (add, bulk add, remove with exit details, stay corrections,
// billing, reopen, finalize, PDF/Excel), the GCESHostel app path (add/remove
// without dates, HEAD department promotion with graduation), and Mess
// Reduction (student submission, deputy warden, warden and office approval).
// No workflow record is written to the database by this script; it only reads.
//
// Expected bills are computed here independently from the raw tables (token
// history, approved Mess Reduction forms, office inputs) and from the
// membership this script itself defines, then compared with the server's bills.
const lib = require('./lib');
const { GH, MR, check, summary, ghLogin, clientIp, sleep, testPhone } = lib;
const fs = require('fs');
const PW = 'Own@Pass123';
const EV = require('path').join(lib.EVIDENCE, 'lifecycle');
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
const today = new Date(Date.now() + 5.5 * 3600e3).toISOString().slice(0, 10);
const addDays = (iso, n) => { const d = new Date(iso + 'T00:00:00Z'); d.setUTCDate(d.getUTCDate() + n); return d.toISOString().slice(0, 10); };

(async () => {
  await db.connect();
  let r = await ghLogin('OFF001', 'Office@123');
  const off = r.json.token;
  const O = (extra = {}) => as('OFF001', off, extra);
  check('Office signs in', !!off, r.status);
  // Adding students is a HEAD / DEV_ADMIN route (existing RBAC rule); the Office role is refused.
  r = await ghLogin('DEV001', 'DevAdmin@123');
  const dev = r.json.token;
  const D = (extra = {}) => as('DEV001', dev, extra);
  const exists = async (reg) => (await q(`select 1 from users where register_number=$1::bigint`, [reg])).length > 0;

  // ── Who is who ────────────────────────────────────────────────────────
  const users = await q(`select u.id, cast(u.register_number as text) reg, u.name, s.dept, s.year, s.gender from students s join users u on u.id=s.user_id`);
  const byReg = Object.fromEntries(users.map((u) => [u.reg, u]));
  // Membership this script expects, per register number: list of [from|null, to|null] (inclusive, charged).
  const member = {};
  for (const u of users) member[u.reg] = [[null, null]];
  // Memberships this script defines itself. Every other student's membership is read from
  // the stays the office recorded (an input, like the tokens and the approved requests),
  // so students admitted or removed elsewhere (other scenarios, the app) are expected too.
  const scripted = new Set();
  const setMember = (reg, periods) => { scripted.add(reg); member[reg] = periods; };
  setMember('830104104001', [[null, '2026-11-20']]);          // Harish Babu: left before V63, kept from the finalized bill
  setMember('830126105202', [['2026-12-05', null]]);          // Kamalesh: joining date the office had entered in December
  const ids = {}; // register -> every account id
  for (const u of users) ids[u.reg] = [u.id];
  ids['830104104001'] = ['3dd23fc7-e81f-409f-aa38-3ca31d1ab409'];
  // Accounts already removed (earlier run of this script) are still known through their stays.
  for (const st of await q(`select register_no reg, student_id::text sid, student_name, dept from student_hostel_stays order by id`)) {
    ids[st.reg] = [...new Set([...(ids[st.reg] || []), st.sid])];
    if (!byReg[st.reg]) byReg[st.reg] = { id: st.sid, reg: st.reg, name: st.student_name, dept: st.dept };
  }

  // ── 1. Admissions through GCESOffice ──────────────────────────────────
  const add = (body) => call(GH, 'POST', '/api/admin/manage/add-single', D({ body }));
  r = await call(GH, 'POST', '/api/admin/manage/add-single', O({ body: { id: '830126104269', name: '', dept: 'CSE', year: 2, gender: 'MALE', joinedOn: '2026-12-01' } }));
  const officeStay = (await q(`select created_by, to_char(joined_on,'YYYY-MM-DD') j from student_hostel_stays where register_no='830126104269' order by id limit 1`))[0];
  check('The Office (STAFF_ADMIN) adds a student with a joining date, recorded as added by OFF001',
    (r.status === 200 || /already/i.test(r.text)) && officeStay && officeStay.created_by === 'OFF001' && officeStay.j === '2026-12-01', `${r.status} ${JSON.stringify(officeStay)}`);
  const N = [
    { reg: '830126104260', dept: 'CSE', year: 2, gender: 'MALE', cat: 'NEW', joined: '2026-11-15' },
    { reg: '830125104355', dept: 'CSE', year: 3, gender: 'MALE', cat: 'LATERAL', joined: '2026-12-05' },
    { reg: '830126106760', dept: 'ECE', year: 2, gender: 'FEMALE', cat: 'TRANSFER', joined: '2026-11-01' }
  ];
  for (const n of N) {
    if (!(await exists(n.reg))) {
    r = await add({ id: n.reg, name: '', dept: n.dept, year: n.year, gender: n.gender, admissionCategory: n.cat, joinedOn: n.joined, admissionNote: 'E2E lifecycle' });
    check(`Office adds ${n.reg} (${n.cat}, joined ${n.joined}; account created ${today})`, r.status === 200, `${r.status} ${r.text.slice(0, 160)}`);
    }
    setMember(n.reg, [[n.joined, null]]);
  }
  // A future joining date more than a month ahead and a malformed category are refused.
  r = await add({ id: '830126104261', name: '', dept: 'CSE', year: 2, gender: 'MALE', joinedOn: addDays(today, 60) });
  check('A joining date two months ahead is refused (nothing created)', r.status === 400 && !(await q(`select 1 from users where register_number=830126104261`)).length, `${r.status} ${r.text.slice(0, 160)}`);
  r = await add({ id: '830126104261', name: '', dept: 'CSE', year: 2, gender: 'MALE', admissionCategory: 'VIP', joinedOn: '2026-12-01' });
  check('An unknown admission category is refused', r.status === 400, `${r.status} ${r.text.slice(0, 160)}`);
  // App-style add with no admission details: joining date not recorded, never guessed.
  if (!(await exists('830126105260'))) {
  r = await add({ id: '830126105260', name: '', dept: 'EEE', year: 2, gender: 'MALE' });
  check('A student added without a joining date (older app path) is accepted', r.status === 200, `${r.status} ${r.text.slice(0, 160)}`);
  }
  setMember('830126105260', [['2026-12-08', null]]); // recorded later in this script
  // Bulk add three first years who joined on 20 Nov.
  if (!(await exists('830127104261'))) {
  r = await call(GH, 'POST', '/api/admin/manage/add-bundle', D({ body: { headId: '', startRegNo: '830127104261', endRegNo: '830127104263', dept: 'CSE', year: 1, gender: 'MALE', excludeRegNos: [], admissionCategory: 'NEW', joinedOn: '2026-11-20' } }));
  check('Office bulk-adds 3 students who joined on 20 Nov', r.status === 200 && /Added 3/.test(r.text), `${r.status} ${r.text.slice(0, 160)}`);
  }
  for (const reg of ['830127104261', '830127104262', '830127104263']) setMember(reg, [['2026-11-20', null]]);
  const fresh = await q(`select cast(u.register_number as text) reg, u.id, st.admission_category cat, st.joined_on::text j, st.resident_before_tracking legacy
                         from users u join student_hostel_stays st on st.student_id=u.id and st.exit_processed_at is null
                         where u.register_number in (830126104260,830125104355,830126106760,830126105260,830127104261,830127104262,830127104263)`);
  for (const f of fresh) ids[f.reg] = [f.id];
  check('Every new student has one open stay with the given category and joining date',
    fresh.length === 7 && fresh.every((f) => !f.legacy) &&
    fresh.find((f) => f.reg === '830125104355').cat === 'LATERAL' && fresh.find((f) => f.reg === '830126106760').j === '2026-11-01' &&
    [null, '2026-12-08'].includes(fresh.find((f) => f.reg === '830126105260').j) && fresh.find((f) => f.reg === '830127104262').j === '2026-11-20', JSON.stringify(fresh));

  // ── 2. Departures through GCESOffice and the app path ─────────────────
  const remove = (reg, exit) => {
    const p = new URLSearchParams(exit ? { ...exit, via: 'OFFICE' } : {});
    return call(GH, 'DELETE', `/api/admin/manage/remove/${reg}?${p}`, O());
  };
  if (await exists('830126103201')) {
  r = await remove('830126103201', { exitReason: 'VACATED', lastDay: addDays(today, 2) });
  check('A last day in the future is refused (the student is still there)', r.status === 400 && !!byReg['830126103201'] && (await q(`select 1 from users where register_number=830126103201`)).length === 1, `${r.status} ${r.text.slice(0, 160)}`);
  }
  const exits = [
    ['830125103201', 'VACATED', '2026-11-19'],      // left in November, removed in December
    ['830126103201', 'TRANSFERRED', '2026-12-03'],  // has an approved leave after leaving and tokens after leaving
    ['830126106251', 'DISCONTINUED', today]         // leaves today
  ];
  for (const [reg, reason, last] of exits) {
    if (await exists(reg)) {
    r = await remove(reg, { exitReason: reason, lastDay: last, note: 'E2E lifecycle' });
    check(`Office removes ${byReg[reg].name} (${reason}, last day ${last})`, r.status === 200, `${r.status} ${r.text.slice(0, 160)}`);
      setMember(reg, [[null, last]]);
    } else {
      // Removed by an earlier run: "today" was that run's day, so use the last day recorded then.
      const rec = (await q(`select last_day::text l from student_hostel_stays where register_no=$1 and exit_processed_at is not null order by id desc limit 1`, [reg]))[0];
      setMember(reg, [[null, rec ? rec.l : last]]);
    }
  }
  if (await exists('830126106201')) {
  r = await call(GH, 'DELETE', '/api/admin/manage/remove/830126106201', O()); // app path, no details
  check('Removal without exit details (older app path) is accepted', r.status === 200, `${r.status} ${r.text.slice(0, 160)}`);
  }
  setMember('830126106201', [[null, '2026-12-09']]); // recorded later in this script
  const kept = await q(`select register_no reg, student_name, exit_reason, last_day::text l, exit_via from student_hostel_stays where register_no in ('830125103201','830126103201','830126106251','830126106201') order by register_no`);
  check('Removed students keep their stay, identity, reason and last day',
    kept.length === 4 && kept.every((k) => k.student_name) && [null, '2026-12-09'].includes(kept.find((k) => k.reg === '830126106201').l) &&
    kept.find((k) => k.reg === '830125103201').l === '2026-11-19' && kept.find((k) => k.reg === '830126103201').exit_via === 'OFFICE', JSON.stringify(kept));
  check('Their token history is kept', (await q(`select count(*)::int n from student_token_history where student_id=$1`, [byReg['830126103201'].id]))[0].n > 0);

  // ── 3. Leaving and rejoining ──────────────────────────────────────────
  const rej = '830126114201'; // E2E Muthu M
  if ((await q(`select 1 from student_hostel_stays where register_no=$1 and exit_processed_at is not null`, [rej])).length === 0) {
  r = await remove(rej, { exitReason: 'VACATED', lastDay: '2026-11-10' });
  check('Office removes a student who left on 10 Nov', r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
  }
  if (!(await exists(rej))) {
  r = await add({ id: rej, name: '', dept: 'MECH', year: 3, gender: 'MALE', joinedOn: '2026-11-05' });
  check('Readmission with a joining date inside the earlier stay is refused', r.status === 400 && /until 2026-11-10/.test(r.text), `${r.status} ${r.text.slice(0, 200)}`);
  r = await add({ id: rej, name: '', dept: 'MECH', year: 3, gender: 'MALE', joinedOn: '2026-11-25' });
  check('Readmission on 25 Nov is accepted', r.status === 200, `${r.status} ${r.text.slice(0, 160)}`);
  }
  const rs = await q(`select student_id, admission_category cat, joined_on::text j, last_day::text l from student_hostel_stays where register_no=$1 order by id`, [rej]);
  check('Rejoin is recorded as a second stay, categorised as a rejoin by default, with a new account',
    rs.length === 2 && rs[1].cat === 'REJOIN' && rs[0].l === '2026-11-10' && rs[1].j === '2026-11-25' && rs[0].student_id !== rs[1].student_id, JSON.stringify(rs));
  ids[rej] = rs.map((x) => x.student_id);
  setMember(rej, [[null, '2026-11-10'], ['2026-11-25', null]]);

  // ── 4. Promotion (office, department) keeps membership; graduates leave ─
  const headF = await ghLogin('830125104251', PW); // E2E Kalaimathi R, female HEAD
  const alreadyPromoted = (await q(`select 1 from student_hostel_stays where register_no='830103106001' and exit_reason='GRADUATED'`)).length > 0;
  if (!alreadyPromoted) {
  const staysBefore = await q(`select register_no, id, joined_on::text j, version from student_hostel_stays where exit_processed_at is null and gender='FEMALE' and dept='ECE' order by register_no`);
  r = await call(GH, 'POST', '/api/admin/manage/students/promote-cascade', as('830125104251', headF.json.token, { body: { headId: headF.json.user?.id || '', dept: 'ECE', confirmation: 'DELETE YEAR 4' } }));
  check('A Hostel Rep (female HEAD) cannot promote students (office only)', r.status === 403, `${r.status} ${r.text.slice(0, 200)}`);
  check('The refused promotion changed nothing', (await q(`select 1 from student_hostel_stays where register_no='830103106001' and exit_reason='GRADUATED'`)).length === 0);
  r = await call(GH, 'POST', '/api/admin/manage/students/promote-cascade', O({ body: { headId: '', dept: 'ECE', gender: 'FEMALE', confirmation: 'DELETE YEAR 4' } }));
  check('The office promotes ECE in the girls hostel (year 4 graduates)', r.status === 200, `${r.status} ${r.text.slice(0, 200)}`);
  const staysAfter = await q(`select register_no, id, joined_on::text j, exit_processed_at, exit_reason from student_hostel_stays where register_no = any($1) order by register_no`, [staysBefore.map((x) => x.register_no)]);
  const promoted = staysAfter.filter((x) => x.register_no !== '830103106001');
  check('Promoted students keep the same open stay (promotion is not a new admission)',
    promoted.length >= 3 && promoted.every((x) => !x.exit_processed_at && staysBefore.find((b) => b.id === x.id && b.j === x.j)), JSON.stringify(promoted));
  const grad = staysAfter.find((x) => x.register_no === '830103106001');
  check('The graduate\'s stay is closed as "completed the course", last day left for the office', grad && grad.exit_processed_at && grad.exit_reason === 'GRADUATED', JSON.stringify(grad));
  }
  setMember('830103106001', [[null, '2026-12-05']]); // recorded later in this script

  // ── 5. Mess Reduction: a new joiner applies, three approvals ──────────
  // A first year from the bulk add: DW01 is the deputy warden for male first years.
  const n1 = '830127104261';
  const prior = await q(`select f.form_id from mr_reduction_form f join mr_student_details d on d.student_id=f.student_id where trim(d.register_no)=$1 and f.current_status='Approved' and f.leave_date='2026-12-20'`, [n1]);
  let formId = prior[0] && prior[0].form_id;
  if (!formId) {
  const first = await ghLogin(n1, n1);
  r = await call(GH, 'POST', '/api/auth/onboarding/complete', { token: first.json.token, body: { name: 'E2E Joiner Naveen', gender: 'MALE', email: 'joiner2@test.local', newPassword: PW, confirmPassword: PW, phoneNumber: testPhone('joiner2@test.local') } });
  check('The new joiner completes first-time setup in GCESHostel', r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
  r = await call(MR, 'POST', '/api/auth/login', { body: { identifier: n1, password: PW } });
  check('The new joiner signs in to Mess Reduction with the central password', r.status === 200 && r.json.token, `${r.status} ${r.text.slice(0, 160)}`);
  const mrTok = r.json.token; const mrSid = r.json.studentId || r.json.student?.studentId;
  await call(MR, 'POST', '/api/student/complete-profile', { token: mrTok, body: { phoneNo: '9876501261', rollNo: '27CS261' } });
  r = await call(MR, 'POST', `/api/student-form/StudentForm/${mrSid}`, { token: mrTok, body: { year: 1, roomNo: 101, leaveDate: '2026-12-20', leaveTime: '08:00', toDate: '2026-12-26', arrivalDate: '2026-12-27', arrivalTime: '18:00', reason: 'E2E: going home after joining' } });
  check('The new joiner submits a mess reduction request (20 to 26 Dec)', r.status === 200 || r.status === 201, `${r.status} ${r.text.slice(0, 200)}`);
  formId = r.json && (r.json.formId || r.json.id);
  const staff = async (who, role) => (await call(MR, 'POST', '/api/staff/login', { body: { userName: who, password: PW, ...(role ? { role } : {}) } })).json.token;
  for (const [who, role, stage] of [['DW01', null, 'deputyWarden'], ['WD01', 'Warden', 'warden'], ['OF02', 'Office', 'office']]) {
    const tk = await staff(who, role);
    if (stage === 'office') await lib.mrOfficeVerify(tk, formId);
    r = await call(MR, 'PATCH', `/api/hostelStaff/staff/${stage}/${formId}?action=Approve`, { token: tk });
    check(`${who} approves at the ${stage} stage`, r.status === 200, `${r.status} ${r.text.slice(0, 160)}`);
  }
  }
  const f = (await q(`select current_status, total_holidays, holiday_deduction_days from mr_reduction_form where form_id=$1`, [formId]))[0];
  // Leave 20 Dec, to 26 Dec, arrive 27 Dec, deduction 3: 21 to 26 Dec in between (6), 3 reduced.
  // In the fixture this request was stored the old way (7 - 3 = 4, no deduction recorded); it counts the same.
  const joinerForm = f && { l: '2026-12-20', t: '2026-12-26', a: '2026-12-27', n: f.total_holidays, k: f.holiday_deduction_days };
  check('The request is approved; with the leaving and arrival days billed it reduces 3 days (deduction 3)', f && f.current_status === 'Approved' && lib.mrDeduction(joinerForm) === 3 && lib.mrReducedDates(joinerForm).length === 3, JSON.stringify(f));

  // ── 6. Readiness: December shows what is missing, by name ─────────────
  const month = async (y, m) => (await call(GH, 'GET', `/api/office/mess-billing/${y}/${m}`, O())).json.data;
  let dec = await month(2026, 12);
  const codes = (v, code) => v.issues.filter((i) => i.code === code).map((i) => (v.lines.find((l) => l.studentId === i.studentId) || {}).registerNo);
  const pendingFix = (await q(`select 1 from student_hostel_stays where register_no='830126105260' and joined_on is null`)).length > 0;
  if (pendingFix) {
  check('December asks for the joining date of the student added without one', codes(dec, 'JOINING_DATE_MISSING').includes('830126105260'), JSON.stringify(codes(dec, 'JOINING_DATE_MISSING')));
  check('December asks for the last day of the removed student without one and of the graduate',
    ['830126106201', '830103106001'].every((x) => codes(dec, 'LAST_DAY_MISSING').includes(x)), JSON.stringify(codes(dec, 'LAST_DAY_MISSING')));
  }
  check('They are still on the December bill (not silently dropped)', ['830126105260', '830126106201', '830103106001'].every((x) => dec.lines.some((l) => l.registerNo === x)));

  // An earlier run of this script already recorded their joining date (below); then it is not asked again.
  const legacyOpen = await q(`select register_no reg from student_hostel_stays where register_no in ('830127114201','830127106251') and joined_on is null and not resident_before_tracking`);
  check('Legacy students whose accounts were created mid-December are asked for a joining date (not assumed resident all month)',
    legacyOpen.every((x) => codes(dec, 'JOINING_DATE_MISSING').includes(x.reg)), JSON.stringify({ open: legacyOpen.map((x) => x.reg), asked: codes(dec, 'JOINING_DATE_MISSING') }));
  setMember('830127114201', [['2026-12-11', null]]);
  setMember('830127106251', [['2026-12-11', null]]);
  // Corrections through the stays API (reason required, audited).
  const stayOf = async (reg) => (await q(`select id from student_hostel_stays where register_no=$1 order by id desc limit 1`, [reg]))[0].id;
  r = await call(GH, 'PUT', `/api/office/stays/${await stayOf('830126105260')}`, O({ body: { joinedOn: '2026-12-08', reason: 'short' } }));
  check('A correction without a proper reason is refused', r.status === 400, `${r.status} ${r.text.slice(0, 120)}`);
  for (const [reg, body] of [
    ['830126105260', { joinedOn: '2026-12-08' }],
    ['830126106201', { lastDay: '2026-12-09', exitReason: 'VACATED' }],
    ['830103106001', { lastDay: '2026-12-05' }],
    ['830127114201', { joinedOn: '2026-12-11' }],
    ['830127106251', { joinedOn: '2026-12-11' }]
  ]) {
    r = await call(GH, 'PUT', `/api/office/stays/${await stayOf(reg)}`, O({ body: { ...body, reason: 'Confirmed from the hostel register (E2E)' } }));
    check(`Office records ${JSON.stringify(body)} for ${reg}`, r.status === 200, `${r.status} ${r.text.slice(0, 160)}`);
  }
  r = await call(GH, 'PUT', `/api/office/stays/${await stayOf('830126105260')}`, O({ body: { lastDay: '2026-12-09', reason: 'Trying to end an open stay here' } }));
  check('An open stay cannot be ended by a correction (removal records departures)', r.status === 400, `${r.status} ${r.text.slice(0, 160)}`);
  const audit = await q(`select action, reason from student_stay_audit a join student_hostel_stays s on s.id=a.stay_id where s.register_no='830126106201' order by a.id`);
  check('The stay history shows the exit and the correction with its reason', audit.map((a) => a.action).join() === 'EXITED,CORRECTED' && /hostel register/.test(audit[1].reason), JSON.stringify(audit));
  r = await call(GH, 'GET', '/api/office/stays?filter=ATTENTION', O());
  const attention = r.json.data.stays.filter((s) => s.registerNo && /^8301/.test(s.registerNo)).map((s) => `${s.registerNo}:${s.needs}`);
  check('Office stays list shows what still needs attention', r.status === 200, attention.join(' '));

  // ── 7. Independent calculation ────────────────────────────────────────
  async function expected(y, m, view) {
    const ym = `${y}-${String(m).padStart(2, '0')}`;
    const days = []; for (let d = new Date(Date.UTC(y, m - 1, 1)); d.getUTCMonth() === m - 1; d.setUTCDate(d.getUTCDate() + 1)) days.push(d.toISOString().slice(0, 10));
    const first = days[0]; const last = days[days.length - 1];
    const common = new Set(view.config.commonReductionDates);
    const idToReg = {}; for (const [reg, list] of Object.entries(ids)) for (const id of list) idToReg[id] = reg;
    const toks = await q(`select student_id, token_name, date::text d from student_token_history where date between $1 and $2`, [first, last]);
    const forms = await q(`select f.form_id, trim(d.register_no) reg, f.leave_date::text l, f.to_date::text t, f.arrival_date::text a, f.total_holidays n, f.holiday_deduction_days k
                           from mr_reduction_form f join mr_student_details d on d.student_id=f.student_id
                           where f.deleted_by_student=false and f.current_status='Approved' and f.leave_date <= $2 and coalesce(f.to_date, f.arrival_date) >= $1`, [first, last]);
    const fromStays = {};
    for (const st of await q(`select register_no reg, case when resident_before_tracking then null else joined_on::text end j, last_day::text l from student_hostel_stays order by id`))
      if (!scripted.has(st.reg)) (fromStays[st.reg] = fromStays[st.reg] || []).push([st.j, st.l]);
    Object.assign(member, fromStays);
    const out = {};
    for (const [reg, periods] of Object.entries(member)) {
      const inStay = new Set(days.filter((d) => periods.some(([a, b]) => (!a || d >= a) && (!b || d <= b))));
      if (!inStay.size) continue;
      const reduced = new Set();
      for (const fm of forms.filter((x) => x.reg === reg)) {
        lib.mrReducedDates(fm).forEach((d) => { if (inStay.has(d)) reduced.add(d); });
      }
      const firstIn = [...inStay].sort()[0];
      const c = { adm: 0, com: 0, red: 0, mess: 0 };
      for (const d of days) {
        if (common.has(d)) c.com++;
        else if (!inStay.has(d) && d < firstIn) c.adm++;
        else if (!inStay.has(d) || reduced.has(d)) c.red++;
        else c.mess++;
      }
      const tk = {};
      for (const t of toks) if (idToReg[t.student_id] === reg && inStay.has(t.d)) tk[t.token_name] = (tk[t.token_name] || 0) + 1;
      out[reg] = { ...c, tk };
    }
    return out;
  }
  function compare(label, view, exp, withMoney) {
    const bad = [];
    const lines = Object.fromEntries(view.lines.map((l) => [l.registerNo, l]));
    for (const reg of new Set([...Object.keys(exp), ...Object.keys(lines)])) {
      const e = exp[reg]; const l = lines[reg];
      if (!e || !l) { bad.push(`${reg}: ${e ? 'missing on the bill' : 'not expected on the bill'}`); continue; }
      const tk = Object.fromEntries(l.tokens.filter((t) => t.count).map((t) => [t.name, t.count]));
      const got = { adm: l.admissionDays, com: l.commonDays, red: l.reductionDays, mess: l.messDays, tk };
      if (JSON.stringify(got) !== JSON.stringify({ ...e, tk: Object.fromEntries(Object.entries(e.tk).sort((a, b) => view.tokens.findIndex((t) => t.name === a[0]) - view.tokens.findIndex((t) => t.name === b[0]))) }))
        bad.push(`${reg}: got ${JSON.stringify(got)} expected ${JSON.stringify(e)}`);
      if (withMoney) {
        const rate = (k) => Number(view.rates[k].approved);
        const tr = Object.fromEntries(view.tokens.map((t) => [t.name, Number(t.rate.approved)]));
        const cur = e.mess * rate('daily') + Object.entries(e.tk).reduce((s, [n, c]) => s + c * tr[n], 0) + (e.mess > 0 ? rate('salary') : 0);
        if (Math.abs(cur - Number(l.currentAmount)) > 0.005) bad.push(`${reg}: current ${l.currentAmount} expected ${cur.toFixed(2)}`);
        if (Math.abs(Number(l.totalAmount) - Number(l.currentAmount) - Number(l.previousDues)) > 0.005) bad.push(`${reg}: total is not current + previous dues`);
      }
    }
    const messSum = Object.values(exp).reduce((s, e) => s + e.mess, 0);
    if (view.rates.daily.divisor !== messSum) bad.push(`daily divisor ${view.rates.daily.divisor} expected ${messSum}`);
    const salaryN = Object.values(exp).filter((e) => e.mess > 0).length;
    if (view.rates.salary.divisor !== salaryN) bad.push(`salary divisor ${view.rates.salary.divisor} expected ${salaryN}`);
    for (const t of view.tokens) {
      const n = Object.values(exp).reduce((s, e) => s + (e.tk[t.name] || 0), 0);
      if (t.consumed !== n) bad.push(`${t.name} consumed ${t.consumed} expected ${n}`);
    }
    check(`${label}: every student's days, tokens${withMoney ? ', amounts' : ''} and the dividing counts match the independent calculation (${Object.keys(exp).length} students)`, !bad.length, bad.slice(0, 12).join(' | '));
  }

  dec = await month(2026, 12);
  check('December has no missing dates left', !dec.issues.some((i) => /MISSING|OVERLAP/.test(i.code)), dec.issues.filter((i) => /MISSING|OVERLAP/.test(i.code)).map((i) => i.message).join(' | '));
  compare('December (draft)', dec, await expected(2026, 12, dec), false);
  const L = (v, reg) => v.lines.find((l) => l.registerNo === reg);
  const abdul = L(dec, '830126103201');
  check('Tokens booked after the last day are not billed and are flagged', abdul && abdul.unbilledTokens > 0 && dec.issues.some((i) => i.code === 'TOKENS_OUTSIDE_STAY' && i.studentId === abdul.studentId), JSON.stringify(abdul && { unbilled: abdul.unbilledTokens }));
  check('An approved leave after the last day is flagged and adds no reduced days', dec.issues.some((i) => i.code === 'REDUCTION_OUTSIDE_STAY' && i.studentId === abdul.studentId) && abdul.reductions.every((x) => x.daysInMonth === 0), JSON.stringify(abdul.reductions));
  const joiner = L(dec, n1);
  // The reduced days follow the leaving day (21, 22, 23 Dec); any that fall on a common
  // reduction date are counted once, as common days, not twice.
  const redOnCommon = lib.mrReducedDates(joinerForm).filter((d) => dec.config.commonReductionDates.includes(d)).length;
  check('The new joiner\'s approved leave reduces December', joiner && joiner.reductionDays === lib.mrReducedDates(joinerForm).length - redOnCommon && joiner.reductions.length === 1, JSON.stringify(joiner && { red: joiner.reductionDays, stored: f.total_holidays, onCommonDates: redOnCommon }));
  check('Removed students are on the bill, marked as removed', ['830126103201', '830126106251', '830126106201', '830103106001'].every((x) => L(dec, x) && L(dec, x).accountActive === false));
  check('A student who left and rejoined is billed once', dec.lines.filter((l) => l.registerNo === rej).length === 1);
  check('The lateral entry who joined on 5 Dec has 4 days of admission reduction', L(dec, '830125104355').admissionDays === 4 - dec.config.commonReductionDates.filter((d) => d < '2026-12-05').length, JSON.stringify(L(dec, '830125104355')));

  // ── 8. November: finalized before, changes shown, reopen, finalize ────
  let nov = await month(2026, 11);
  const rev0 = nov.revision;
  check('November is still finalized and unchanged by today\'s records', nov.status === 'FINALIZED' && rev0 >= 2, `${nov.status} rev ${nov.revision}`);
  const changed = nov.changesSinceFinalization.map((c) => c.registerNo).sort();
  // Revision 2 predates this script; a later revision was finalized by an earlier run, before
  // two legacy students created in December were (wrongly) counted for all of November.
  // On a later run the finalized revision already includes this script's records, so the
  // students that must be listed are those whose independently computed bill differs from it.
  const differing = (view, exp) => {
    const lines = Object.fromEntries(view.lines.map((l) => [l.registerNo, l]));
    return [...new Set([...Object.keys(exp), ...Object.keys(lines)])].filter((reg) => {
      const e = exp[reg]; const l = lines[reg];
      if (!e || !l) return true;
      const tk = Object.fromEntries(l.tokens.filter((t) => t.count).map((t) => [t.name, t.count]));
      return e.adm !== l.admissionDays || e.com !== l.commonDays || e.red !== l.reductionDays || e.mess !== l.messDays ||
        JSON.stringify(Object.entries(e.tk).sort()) !== JSON.stringify(Object.entries(tk).sort());
    }).sort();
  };
  const wantChanged = rev0 > 2 ? differing(nov, await expected(2026, 11, nov)) : ['830125103201', '830126114201', '830126104260', '830126106760', '830127104261', '830127104262', '830127104263', '830126105202'].sort();
  check('November lists exactly the students whose bills changed since finalization', JSON.stringify(changed) === JSON.stringify(wantChanged), `got ${changed} want ${wantChanged}`);
  const novBefore = nov.lines;
  r = await call(GH, 'POST', '/api/office/mess-billing/2026/11/reopen', O({ body: { reason: 'Admissions and departures recorded after finalization (E2E lifecycle)' } }));
  check('Office reopens November with a reason', r.status === 200, `${r.status} ${r.text.slice(0, 160)}`);
  nov = await month(2026, 11);
  check('November has nothing blocking', !nov.issues.some((i) => i.severity === 'BLOCKING'), nov.issues.filter((i) => i.severity === 'BLOCKING').map((i) => i.message).join(' | '));
  compare('November (reopened)', nov, await expected(2026, 11, nov), true);
  r = await call(GH, 'POST', '/api/office/mess-billing/2026/11/finalize', O({ body: { version: nov.version } }));
  check('Office finalizes November again', r.status === 200, `${r.status} ${r.text.slice(0, 200)}`);
  nov = await month(2026, 11);
  check('November next revision is finalized and matches today\'s records', nov.status === 'FINALIZED' && nov.revision === rev0 + 1 && nov.changesSinceFinalization.length === 0, `${nov.status} ${nov.revision} ${nov.changesSinceFinalization.length}`);
  const untouched = novBefore.filter((b) => !wantChanged.includes(b.registerNo));
  const diff = untouched.filter((b) => { const a = nov.lines.find((x) => x.studentId === b.studentId); return !a || a.messDays !== b.messDays || a.totalAmount !== b.totalAmount || JSON.stringify(a.tokens) !== JSON.stringify(b.tokens); });
  check(`Students not affected keep identical November bills (${untouched.length} students)`, !diff.length, diff.map((d) => d.registerNo).join());
  const aad = L(nov, '830125103201');
  check('The student who left on 19 Nov is billed to 19 Nov and shown as vacated', aad && aad.vacatedOn === '2026-11-19' && aad.messDays < 19, JSON.stringify(aad && { mess: aad.messDays, v: aad.vacatedOn }));
  const mu = L(nov, rej);
  check('The student who left on 10 Nov and rejoined on 25 Nov is billed for both stays only', mu && mu.reductionDays >= 14 && mu.messDays <= 16, JSON.stringify(mu && { mess: mu.messDays, red: mu.reductionDays }));
  check('Kamalesh (joined 5 Dec) is no longer billed for November', !L(nov, '830126105202'));
  check('Harish (left 20 Nov, removed earlier) is still billed for November', !!L(nov, '830104104001'));

  // ── 9. Official reports ───────────────────────────────────────────────
  for (const h of ['POTHIGAI', 'KAVERI']) {
    for (const kind of ['pdf', 'xlsx']) {
      const res = await fetch(`${GH}/api/office/mess-billing/2026/11/report.${kind}?hostel=${h}`, { headers: { Authorization: `Bearer ${off}`, 'X-Forwarded-For': clientIp('OFF001') } });
      const buf = Buffer.from(await res.arrayBuffer());
      fs.writeFileSync(`${EV}/nov_${h}.${kind}`, buf);
      check(`November ${h} ${kind.toUpperCase()} report generated`, res.status === 200 && buf.length > 1000, `${res.status} ${buf.length} bytes`);
    }
  }
  fs.writeFileSync(`${EV}/nov_view.json`, JSON.stringify(nov, null, 2));
  fs.writeFileSync(`${EV}/dec_view.json`, JSON.stringify(dec, null, 2));
  await db.end();
  summary();
})().catch(async (e) => { console.error(e); process.exitCode = 1; try { await db.end(); } catch {} });
