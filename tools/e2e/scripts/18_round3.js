// Round 3: office admissions with real dates, planned (future) departures and billing,
// Mess Reduction extra requests decided in GCES Office, retired destructive MR
// endpoints, central MR departments, Outpass type rules and automatic parent redial.
// Workflows go through the applications' APIs; the database is only read.
const lib = require('./lib');
const { GH, MR, OP, check, summary, ghLogin, clientIp, sleep } = lib;
const fs = require('fs');
const path = require('path');
const PW = 'Own@Pass123';
const EV = path.join(lib.EVIDENCE, 'round3');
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
const istToday = () => new Date(Date.now() + 330 * 60000).toISOString().slice(0, 10);
const addDays = (iso, n) => { const d = new Date(iso + 'T00:00:00Z'); d.setUTCDate(d.getUTCDate() + n); return d.toISOString().slice(0, 10); };
const save = (name, data) => fs.writeFileSync(path.join(EV, name), typeof data === 'string' ? data : JSON.stringify(data, null, 2));
const dstr = (v) => (v instanceof Date ? new Date(v.getTime() + 330 * 60000).toISOString().slice(0, 10) : v);

(async () => {
  await db.connect();
  const today = istToday();
  const off = (await ghLogin('OFF001', 'Office@123')).json.token;
  const O = (extra = {}) => as('OFF001', off, extra);
  const offId = 'OFF001';

  // ── A. The office adds a student with the real admission and joining date ──
  let regno = null;
  for (let n = 290; n < 300 && !regno; n++) {
    const cand = `830127104${n}`;
    if (!(await q(`select 1 from users where id=$1 or register_number::text=$1 union all select 1 from student_hostel_stays where register_no=$1`, [cand])).length) regno = cand;
  }
  const joinedOn = addDays(today, -3);
  let r = await call(GH, 'POST', '/api/admin/manage/add-single', O({ body: { id: regno, dept: 'CSE', year: 1, gender: 'MALE', admissionCategory: 'LATERAL', joinedOn, admissionNote: 'E2E round 3 admission' } }));
  check('Office (STAFF_ADMIN) adds a single student', r.status === 200, `${r.status} ${r.text.slice(0, 200)}`);
  let stay = (await q(`select s.*, u.id uid from student_hostel_stays s join users u on u.id=s.student_id where u.id=$1 or u.register_number::text=$1`, [regno]))[0];
  check('The stay records the admission category and the actual joining day', stay && stay.admission_category === 'LATERAL' && dstr(stay.joined_on) === joinedOn, stay && `${stay.admission_category} ${dstr(stay.joined_on)}`);
  r = await call(GH, 'POST', '/api/admin/manage/add-single', O({ body: { id: '830127104199', dept: 'CSE', year: 1, gender: 'MALE', joinedOn: addDays(today, 40) } }));
  check('A joining day far in the future is refused', r.status === 400, `${r.status} ${r.text.slice(0, 200)}`);
  const head = await ghLogin('830125104202', PW);
  r = await call(GH, 'PUT', `/api/admin/manage/students/${regno}/planned-departure`, as('830125104202', head.json.token, { body: { exitReason: 'VACATED', lastDay: addDays(today, 2) } }));
  check('A student HEAD cannot plan a departure (office only)', r.status === 403, `${r.status} ${r.text.slice(0, 160)}`);

  // ── B. Planned departure for a resident (Naveen) ──────────────────────
  const navReg = '830127104261';
  const navUser = (await q(`select id from users where id=$1 or register_number::text=$1`, [navReg]))[0].id;
  // The last day falls the day before the latest menu token of the coming week, so one token
  // falls after it and one before it, whatever weekday the run is on.
  const dowNames = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'];
  const tokenDates = (await q(`select day from menu_tokens`)).map((t) => {
    for (let i = 0; i < 7; i++) { const d = addDays(today, i); if (dowNames[new Date(d + 'T00:00:00Z').getUTCDay()] === String(t.day).toUpperCase()) return d; }
    return null;
  }).filter(Boolean).sort();
  const planDay = tokenDates.length ? [addDays(tokenDates[tokenDates.length - 1], -1), addDays(today, 1)].sort().pop() : addDays(today, 5);
  r = await call(GH, 'PUT', `/api/admin/manage/students/${navReg}/planned-departure`, O({ body: { lastDay: planDay } }));
  check('A plan without a reason is refused', r.status === 400 && /why/i.test(r.text), `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(GH, 'PUT', `/api/admin/manage/students/${navReg}/planned-departure`, O({ body: { exitReason: 'VACATED', lastDay: addDays(today, 400) } }));
  check('A plan more than a year ahead is refused', r.status === 400, `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(GH, 'PUT', `/api/admin/manage/students/${navReg}/planned-departure`, O({ body: { exitReason: 'TRANSFERRED', lastDay: planDay, note: 'E2E: transfer approved by the principal' } }));
  check('Office records a future departure', r.status === 200 && r.json.data.plannedLastDay === planDay && r.json.data.status !== 'EXITED', `${r.status} ${r.text.slice(0, 250)}`);
  save('B_plan.json', r.json);
  const navStay = (await q(`select * from student_hostel_stays where student_id=$1 and exit_processed_at is null`, [navUser]))[0];
  check('The student is still resident with the plan stored and attributed', navStay && dstr(navStay.planned_last_day) === planDay && navStay.planned_by === offId, navStay && `${dstr(navStay.planned_last_day)} by ${navStay.planned_by}`);
  r = await call(GH, 'GET', `/api/office/stays?filter=PLANNED&q=${navReg}`, O());
  check('The office list shows the student under "planned departures"', r.status === 200 && r.json.data.stays.some((s) => s.plannedLastDay === planDay), `${r.status}`);
  const audit = await q(`select action, actor_id, reason from student_stay_audit where stay_id=$1 order by id desc limit 1`, [navStay.id]);
  check('The plan is in the stay history with the office user', audit[0] && /DEPARTURE_PLANNED/.test(audit[0].action) && audit[0].actor_id === offId, JSON.stringify(audit[0]));

  // Token bookings after the last day are refused, before it are allowed.
  const nav = await ghLogin(navReg, PW);
  const N = (extra = {}) => as(navReg, nav.json.token, extra);
  r = await call(GH, 'GET', '/api/student/room', N());
  if (!(r.json && r.json.data && r.json.data.roomNumber)) {
    r = await call(GH, 'PUT', '/api/student/room', N({ body: { roomNumber: '101' } }));
    check('Naveen records the room number (the hostel app asks for it before meals)', r.status === 200, `${r.status} ${r.text.slice(0, 200)}`);
  }
  const toks = await q(`select id, token_name, day from menu_tokens order by id`);
  const dow = ['SUNDAY', 'MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY'];
  const nextDate = (day) => { for (let i = 0; i < 7; i++) { const d = addDays(today, i); if (dow[new Date(d + 'T00:00:00Z').getUTCDay()] === day.toUpperCase()) return d; } };
  const after = toks.find((t) => nextDate(t.day) > planDay), before = toks.find((t) => nextDate(t.day) <= planDay);
  r = await call(GH, 'POST', '/api/update_token', N({ body: { id: navUser, tokenName: after.token_name, isToken: true, isAlwaysToken: false, tokenId: Number(after.id) } }));
  check(`Booking ${after.token_name} on ${nextDate(after.day)} (after the last day) is refused`, r.status === 400 && /leaving the hostel/.test(r.text), `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(GH, 'POST', '/api/update_token', N({ body: { id: navUser, tokenName: before.token_name, isToken: true, isAlwaysToken: true, tokenId: Number(before.id) } }));
  check('A permanent ("always") booking is refused while a departure is planned', r.status === 400 && /leaving the hostel/.test(r.text), `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(GH, 'POST', '/api/update_token', N({ body: { id: navUser, tokenName: before.token_name, isToken: true, isAlwaysToken: false, tokenId: Number(before.id) } }));
  check(`Booking ${before.token_name} on ${nextDate(before.day)} (before the last day) is not blocked by the plan`, !/leaving the hostel/.test(r.text), `${r.status} ${r.text.slice(0, 160)}`);
  if (r.status === 200) await call(GH, 'POST', '/api/update_token', N({ body: { id: navUser, tokenName: before.token_name, isToken: false, isAlwaysToken: false, tokenId: Number(before.id) } }));

  // ── C. Billing will not finalize on an unconfirmed plan ──────────────
  const [y, m] = today.split('-').map(Number);
  const planInMonth = planDay.slice(0, 7) === today.slice(0, 7);
  r = await call(GH, 'GET', `/api/office/mess-billing/${y}/${m}`, O());
  save('C_billing_view.json', r.json);
  if (planInMonth) {
    const iss = JSON.stringify(r.json).match(/\{[^{}]*"code":"DEPARTURE_NOT_CONFIRMED"[^{}]*\}/g) || [];
    const mine = iss.map((x) => JSON.parse(x)).find((x) => x.studentId === navUser);
    check('The month\'s billing shows a BLOCKING DEPARTURE_NOT_CONFIRMED issue for the student', r.status === 200 && mine && mine.severity === 'BLOCKING' && mine.message.includes(planDay), mine && mine.message);
    // Finalizing an open month is refused anyway; the calculator tests cover a finished month with an unconfirmed plan.
  } else {
    check('A plan in a later month does not block this month', r.status === 200 && !/DEPARTURE_NOT_CONFIRMED/.test(r.text), `${r.status}`);
  }

  r = await call(GH, 'DELETE', `/api/admin/manage/students/${navReg}/planned-departure?reason=short`, O());
  check('Cancelling a plan needs a reason of at least 10 characters', r.status === 400, `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(GH, 'DELETE', `/api/admin/manage/students/${navReg}/planned-departure?reason=${encodeURIComponent('Transfer withdrawn by the family')}`, O());
  check('Office cancels the plan with a reason; the student stays', r.status === 200 && !r.json.data.plannedLastDay && !r.json.data.lastDay, `${r.status} ${r.text.slice(0, 200)}`);
  r = await call(GH, 'GET', `/api/office/mess-billing/${y}/${m}`, O());
  check('After cancelling, the billing issue is gone', r.status === 200 && !(r.text.includes(navReg) && /DEPARTURE_NOT_CONFIRMED/.test(r.text)), `${r.status}`);

  // A plan that has come due: removal uses the planned day and reason.
  r = await call(GH, 'PUT', `/api/admin/manage/students/${regno}/planned-departure`, O({ body: { exitReason: 'DISCONTINUED', lastDay: today, note: 'E2E: left after counselling' } }));
  check('Office plans the new student\'s departure for today', r.status === 200, `${r.status} ${r.text.slice(0, 200)}`);
  r = await call(GH, 'DELETE', `/api/admin/manage/remove/${regno}?via=OFFICE`, O());
  check('Removing the student without re-entering details succeeds', r.status === 200, `${r.status} ${r.text.slice(0, 200)}`);
  stay = (await q(`select * from student_hostel_stays where id=$1`, [stay.id]))[0];
  check('The exit uses the planned last day and reason, attributed to the office user, and the plan is cleared',
    stay.exit_processed_at && dstr(stay.last_day) === today && stay.exit_reason === 'DISCONTINUED' && stay.exit_processed_by === offId && !stay.planned_last_day,
    `${dstr(stay.last_day)} ${stay.exit_reason} ${stay.exit_processed_by} planned=${stay.planned_last_day}`);
  check('The stay keeps the admission note and adds the planned departure note', /E2E round 3 admission/.test(stay.notes || '') && /Exit: E2E: left after counselling/.test(stay.notes || ''), JSON.stringify(stay.notes));
  save('B_exit_from_plan.json', stay);

  // ── D. Mess Reduction extra requests decided in GCES Office ──────────
  const mrStu = await call(MR, 'POST', '/api/auth/login', { body: { identifier: navReg, password: PW } });
  const mrSid = (await q(`select student_id from mr_student_details where register_no=$1`, [navReg]))[0].student_id;
  const pend = await q(`select id from mr_extra_submission_request where student_id=$1 and status='PENDING'`, [mrSid]);
  let reqId = pend[0] && pend[0].id;
  if (!reqId) {
    r = await call(MR, 'POST', `/api/student-form/extra-submission/${mrSid}`, { token: mrStu.json.token, body: { reason: 'E2E: going home for a family function, need one more form' } });
    check('Student asks for an extra submission in Mess Reduction', r.status === 200, `${r.status} ${r.text.slice(0, 200)}`);
    reqId = r.json && r.json.id;
  }
  r = await call(GH, 'GET', '/api/office/mess-reduction/access', O());
  check('OFF001 (no Mess Reduction admin assignment) is not offered the requests', r.status === 200 && r.json.data.extraRequests === false, `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(GH, 'GET', '/api/office/mess-reduction/extra-requests', O());
  check('OFF001 cannot list the requests', r.status === 403, `${r.status}`);
  const of2 = (await ghLogin('OF02', PW)).json.token;
  const F = (extra = {}) => as('OF02', of2, extra);
  r = await call(GH, 'GET', '/api/office/mess-reduction/access', F());
  check('OF02 (assigned Mess Reduction admin) is offered the requests', r.status === 200 && r.json.data.extraRequests === true, `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(GH, 'GET', '/api/office/mess-reduction/extra-requests', F());
  check('OF02 sees the pending request with the student\'s details', r.status === 200 && r.json.data.some((x) => x.id === reqId && x.registerNo === navReg), `${r.status} ${r.text.slice(0, 200)}`);
  save('D_list.json', r.json);
  const mrBefore = (await q(`select extra_submission_granted g, last_submission_date d from mr_student_details where student_id=$1`, [mrSid]))[0];
  r = await call(GH, 'POST', '/api/office/mess-reduction/extra-requests/decisions', F({ body: { ids: [reqId, 999999], decision: 'APPROVE' } }));
  check('OF02 approves; an unknown id is reported as skipped, not silently dropped', r.status === 200 && r.json.data.decided.includes(reqId) && r.json.data.skipped.some((s) => s.id === 999999), `${r.status} ${r.text.slice(0, 250)}`);
  save('D_decision.json', r.json);
  const row = (await q(`select status, approved_by, approved_at from mr_extra_submission_request where id=$1`, [reqId]))[0];
  check('The request names the real staff member who decided it', row.status === 'APPROVED' && /\(OF02\)$/.test(row.approved_by) && row.approved_at, JSON.stringify(row));
  const after2 = (await q(`select extra_submission_granted g from mr_student_details where student_id=$1`, [mrSid]))[0];
  const sameDay = mrBefore.d && dstr(mrBefore.d) === today;
  check('The student is granted one more submission today', after2.g === (sameDay ? (mrBefore.g || 0) + 1 : 1), `before ${mrBefore.g} (${dstr(mrBefore.d)}) after ${after2.g}`);
  const note = await q(`select type from mr_app_notification where recipient_username=$1 and related_form_id=$2 order by id desc limit 1`, [navReg, reqId]);
  check('The student is notified of the approval', note[0] && note[0].type === 'EXTRA_APPROVED', JSON.stringify(note));
  const al = await q(`select event_type, performed_by from mr_audit_log where event_type like 'EXTRA_REQUEST_%' order by id desc limit 1`);
  check('The decision is in the Mess Reduction audit log under OF02', al[0] && al[0].event_type === 'EXTRA_REQUEST_APPROVED' && /OF02/.test(al[0].performed_by), JSON.stringify(al));
  r = await call(GH, 'POST', '/api/office/mess-reduction/extra-requests/decisions', F({ body: { ids: [reqId], decision: 'REJECT' } }));
  check('A decided request cannot be decided again', r.status === 200 && r.json.data.decided.length === 0 && r.json.data.skipped.length === 1, `${r.status} ${r.text.slice(0, 200)}`);

  // Old Mess Reduction admin paths are retired, with a pointer to GCES Office.
  const mrAdm = (await call(MR, 'POST', '/api/staff/login', { body: { userName: 'OF02', password: PW, role: 'ADMIN' } })).json.token;
  const retired = [
    ['POST', `/api/admin/extra-submissions/${reqId}/approve`, {}],
    ['POST', '/api/admin/extra-submissions/bulk-approve', { ids: [reqId] }],
    ['POST', '/api/admin/truncate-transactional-data', {}],
    ['DELETE', `/api/admin/students/${mrSid}`, undefined],
    ['POST', '/api/admin/students/bulk-delete', { ids: [mrSid] }],
    ['POST', '/api/admin/students', { name: 'x' }],
    ['POST', '/api/departments', { name: 'Fake', code: 'FK' }],
  ];
  for (const [method, p, body] of retired) {
    r = await call(MR, method, p, { token: mrAdm, body });
    check(`Mess Reduction ${method} ${p} is retired (410)`, r.status === 410, `${r.status} ${r.text.slice(0, 140)}`);
  }
  check('The student\'s Mess Reduction data is intact after the retired delete calls', (await q(`select 1 from mr_student_details where student_id=$1`, [mrSid])).length === 1);
  r = await call(MR, 'GET', '/api/departments/active', { token: mrAdm });
  const central = await q(`select code from departments`);
  check('Mess Reduction lists the central departments', r.status === 200 && central.every((d) => r.text.includes(d.code)), `${r.status} ${r.text.slice(0, 200)}`);

  // ── E. Outpass rules from the central settings ───────────────────────
  r = await call(GH, 'GET', '/api/office/app-settings', O());
  const keys = r.json.data.settings.filter((s) => s.app === 'OUTPASS').map((s) => s.key);
  check('Office shows the Outpass type rules', ['OUT_EARLIEST_TIME', 'OUT_LATEST_TIME', 'OUTING_DURATION_HOURS', 'OUTING_RETURN_LATEST_TIME', 'OUTING_MIN_YEAR'].every((k) => keys.includes(k)), keys.join(','));
  const opStu = (await call(OP, 'POST', '/api/auth/login', { body: { role: 'student', username: '830101104001', password: PW } })).json.token;
  r = await call(OP, 'GET', '/api/requests/policy', { token: opStu });
  check('Outpass policy shows the current outing year (4)', r.status === 200 && JSON.stringify(r.json).includes('"outingMinYear":4'), r.text.slice(0, 300));
  const setOp = (key, value, expectedValue) => call(GH, 'PUT', `/api/office/app-settings/OUTPASS/${key}`, O({ body: { value: String(value), reason: 'Hostel committee decision (E2E round 3)', expectedValue: String(expectedValue) } }));
  r = await setOp('OUT_EARLIEST_TIME', '19:00', '06:00');
  check('An earliest out time after the latest out time is refused', r.status === 400, `${r.status} ${r.text.slice(0, 160)}`);
  r = await setOp('OUTING_MIN_YEAR', 1, 4);
  check('Office allows outings from year 1', r.status === 200, `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(OP, 'GET', '/api/requests/policy', { token: opStu });
  check('Outpass follows immediately', JSON.stringify(r.json).includes('"outingMinYear":1'), r.text.slice(0, 300));
  // A year-1 student can now create an outing on Saturday (today if Saturday, else next Saturday).
  let sat = today; while (new Date(sat + 'T00:00:00Z').getUTCDay() !== 6) sat = addDays(sat, 1);
  const now = new Date(Date.now() + 330 * 60000);
  // Late on a Saturday a 4-hour outing no longer ends by 18:00: use next Saturday instead,
  // so the check runs whatever the time of day.
  if (sat === today && Math.max(now.getUTCHours() + 1, 6) + 4 > 18) sat = addDays(sat, 7);
  const outTime = sat === today ? `${String(Math.max(now.getUTCHours() + 1, 6)).padStart(2, '0')}:00` : '10:00';
  const outing = { room: '101', dest: 'Town', fromDate: `${sat}T${outTime}`, toDate: `${sat}T${String(Number(outTime.slice(0, 2)) + 4).padStart(2, '0')}:00`, travel: 'Bus', parentPhone: '9876501234', reason: 'E2E outing (year rule)', requestType: 'outing' };
  const outingPossible = Number(outTime.slice(0, 2)) + 4 <= 18;
  r = await setOp('OUTING_MIN_YEAR', 4, 1);
  check('Office restores the outing year to 4', r.status === 200, `${r.status} ${r.text.slice(0, 160)}`);
  if (outingPossible) {
    r = await call(OP, 'POST', '/api/requests', { token: opStu, body: outing });
    check('With the rule back at year 4, a year-1 outing is refused by the server', r.status === 400, `${r.status} ${r.text.slice(0, 200)}`);
  }

  // ── F. Parent call attempts setting is enforced ──────────────────────
  const wd = (await call(OP, 'POST', '/api/auth/login', { body: { role: 'warden', username: 'WD01', password: PW } })).json.token;
  const ctl = (await call(OP, 'POST', '/api/auth/login', { body: { role: 'controller', username: 'WD01', password: PW } })).json.token;
  let pending = (await q(`select id, "requestId" from op_out_requests where reg='830101104001' and status='pending_staff' order by "createdAt" desc limit 1`))[0];
  if (!pending) {
    let mon = addDays(today, 1); while (new Date(mon + 'T00:00:00Z').getUTCDay() !== 1) mon = addDays(mon, 1);
    r = await call(OP, 'POST', '/api/requests', { token: opStu, body: { room: '101', dest: 'Trichy', fromDate: `${mon}T17:30`, toDate: `${addDays(mon, 1)}T17:00`, travel: 'Bus', parentPhone: '9876501234', reason: 'E2E parent call attempts', requestType: 'weekend' } });
    check('Student creates a weekend outpass', r.status === 200 || r.status === 201, `${r.status} ${r.text.slice(0, 200)}`);
    pending = (await q(`select id, "requestId" from op_out_requests where reg='830101104001' and status='pending_staff' order by "createdAt" desc limit 1`))[0];
  }
  r = await call(OP, 'PATCH', `/api/requests/${pending.id}/action`, { token: wd, body: { action: 'staff_approved' } });
  check('Warden approves; the automatic parent call starts (attempt 1)', r.status === 200, `${r.status} ${r.text.slice(0, 200)}`);
  const max = Number((await q(`select value from op_settings where key='PARENT_CALL_ATTEMPTS'`))[0].value);
  const seen = [];
  for (let i = 0; i < max; i++) {
    r = await call(OP, 'POST', `/api/controller/record-call-outcome/${pending.id}`, { token: ctl, body: { outcome: 'NOT_ANSWERED' } });
    const rq = (await q(`select "callAttempts" a, "parentVerificationStatus" p, "controllerActionRequired" c, "callHistory" h from op_out_requests where id=$1`, [pending.id]))[0];
    seen.push({ status: r.status, attempts: rq.a, verification: rq.p, controllerAction: rq.c, calls: rq.h.length });
  }
  save('F_parent_calls.json', seen);
  const redials = seen.slice(0, max - 1);
  check(`Unanswered automatic calls are redialled up to PARENT_CALL_ATTEMPTS (${max})`, redials.every((s, i) => s.status === 200 && s.attempts === i + 2 && s.verification === 'PENDING' && !s.controllerAction), JSON.stringify(redials));
  const last = seen[max - 1];
  check(`After ${max} unanswered calls the controller must act`, last.status === 200 && last.attempts === max && last.verification === 'NOT_ANSWERED' && last.controllerAction === true, JSON.stringify(last));
  const hist = await q(`select "actorName", "actorRole", remarks from op_approval_history where "outRequestId"=$1 order by id desc limit 1`, [pending.id]);
  check('The escalation is recorded under the controller who recorded it', hist[0] && hist[0].actorRole === 'controller' && /WD01|Warden/i.test(`${hist[0].actorName} ${hist[0].remarks}`), JSON.stringify(hist[0]));

  // ── G. QR verification needs a signed-in gate user ───────────────────
  r = await call(OP, 'POST', '/api/qr/verify', { body: { token: 'x' } });
  check('QR verification without signing in is refused', r.status === 401, `${r.status}`);
  r = await call(OP, 'GET', '/api/qr/abc');
  check('QR lookup without signing in is refused', r.status === 401, `${r.status}`);
  r = await call(OP, 'POST', '/api/qr/verify', { token: opStu, body: { token: 'x' } });
  check('A student cannot use QR verification', r.status === 401 || r.status === 403, `${r.status}`);

  // ── H. Privileged changes are attributed; promotion counts match what the actions touch ──
  const dev = (await ghLogin('DEV001', 'DevAdmin@123')).json.token;
  const D = (extra = {}) => as('DEV001', dev, extra);
  const target = (await q(`select u.id from users u join students s on s.user_id=u.id where u.register_number=830125104201`))[0].id;
  const auditMax = (await q(`select coalesce(max(id),0)::int m from admin_audit_log`))[0].m;
  r = await call(GH, 'PUT', `/api/admin/manage/student/role?targetId=${target}&newRole=NORMAL`, D());
  check('DEV_ADMIN changes a student\'s role', r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
  r = await call(GH, 'PUT', `/api/admin/manage/student/role?targetId=${target}&newRole=NONE`, D());
  const roleAudit = await q(`select actor_id, target_id, previous_value, new_value from admin_audit_log where id > $1 and action_type='ROLE_CHANGE' order by id`, [auditMax]);
  check('Each role change is in the admin audit log with who made it, the old and the new role',
    roleAudit.length === 2 && roleAudit.every((x) => x.actor_id === 'DEV001' && x.target_id === target) && roleAudit[0].new_value === 'NORMAL' && roleAudit[1].previous_value === 'NORMAL' && roleAudit[1].new_value === 'NONE', JSON.stringify(roleAudit));
  const byGender = Object.fromEntries((await q(`select gender, count(*)::int n from students where year > 0 group by gender`)).map((x) => [x.gender, x.n]));
  r = await call(GH, 'GET', '/api/admin/manage/students/counts', D());
  check('DEV_ADMIN promotion counts cover both hostels (the students its promotion acts on)', r.status === 200 && r.json.data.totalCount === (byGender.MALE || 0) + (byGender.FEMALE || 0), JSON.stringify(r.json && r.json.data));
  r = await call(GH, 'GET', '/api/admin/manage/students/counts', as('830125104202', head.json.token));
  check('A HEAD\'s counts cover their own hostel only', r.status === 200 && r.json.data.totalCount === byGender.MALE && /MALE/.test(r.json.data.scope), JSON.stringify(r.json && r.json.data));

  await db.end();
  summary();
})().catch(async (e) => { console.error(e); try { await db.end(); } catch {} process.exitCode = 1; });
