// Central administration: Mess Reduction and Outpass settings are changed only in
// GCES Office (GCESHostel /api/office/app-settings) and the real workflows of both
// applications follow them. Everything goes through the applications' APIs; the
// database is only read.
const lib = require('./lib');
const { GH, MR, OP, check, summary, ghLogin, clientIp, sleep, testPhone } = lib;
const fs = require('fs');
const PW = 'Own@Pass123';
const EV = require('path').join(lib.EVIDENCE, 'central');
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

(async () => {
  await db.connect();
  const off = (await ghLogin('OFF001', 'Office@123')).json.token;
  const O = (extra = {}) => as('OFF001', off, extra);
  const set = (app, key, value, reason = 'Hostel committee decision (E2E central settings)', expectedValue) =>
    call(GH, 'PUT', `/api/office/app-settings/${app}/${key}`, O({ body: { value: String(value), reason, ...(expectedValue !== undefined ? { expectedValue: String(expectedValue) } : {}) } }));
  const auditBefore = (await q(`select count(*)::int n from app_settings_audit`))[0].n;

  // ── 1. One place, office only ─────────────────────────────────────────
  let r = await call(GH, 'GET', '/api/office/app-settings', O());
  const ov = r.json && r.json.data;
  check('Office sees every Mess Reduction and Outpass setting in one place', r.status === 200 && ov.settings.length === 13 &&
    ov.settings.filter((s) => s.app === 'MESS_REDUCTION').length === 3 && ov.settings.filter((s) => s.app === 'OUTPASS').length === 10, `${r.status} ${ov && ov.settings.map((s) => s.key)}`);
  const mrDb = Object.fromEntries((await q(`select setting_key k, setting_value v from mr_system_settings`)).map((x) => [x.k, x.v]));
  const opDb = Object.fromEntries((await q(`select key k, value v from op_settings`)).map((x) => [x.k, x.v]));
  check('The values shown are the ones each application reads (one copy, no duplicate store)',
    ov.settings.every((s) => (s.value ?? null) === ((s.app === 'OUTPASS' ? opDb : mrDb)[s.key] ?? null)), JSON.stringify(ov.settings.map((s) => [s.key, s.value])));
  fs.writeFileSync(`${EV}/overview_before.json`, JSON.stringify(ov, null, 2));
  const original = Object.fromEntries(ov.settings.map((s) => [`${s.app}/${s.key}`, s.value ?? s.defaultValue]));

  const head = await ghLogin('830125104202', PW);
  r = await call(GH, 'GET', '/api/office/app-settings', as('830125104202', head.json.token));
  check('A student HEAD cannot open the settings', r.status === 403, r.status);
  r = await call(GH, 'PUT', '/api/office/app-settings/MESS_REDUCTION/HOLIDAY_DEDUCTION_DAYS', as('830125104202', head.json.token, { body: { value: '0', reason: 'Trying to change the rule' } }));
  check('A student HEAD cannot change a setting', r.status === 403, r.status);
  r = await call(GH, 'GET', '/api/office/app-settings');
  check('Without signing in the settings are refused', r.status === 401 || r.status === 403, r.status);

  // ── 2. Validation and accountability ──────────────────────────────────
  r = await set('MESS_REDUCTION', 'HOLIDAY_DEDUCTION_DAYS', 99);
  check('A value outside the allowed range is refused', r.status === 400 && /between 0 and 15/.test(r.text), `${r.status} ${r.text.slice(0, 160)}`);
  r = await set('MESS_REDUCTION', 'HOLIDAY_DEDUCTION_DAYS', 2, 'short');
  check('A change without a proper reason is refused', r.status === 400 && /reason/.test(r.text), `${r.status} ${r.text.slice(0, 160)}`);
  r = await set('MESS_REDUCTION', 'HOLIDAY_DEDUCTION_DAYS', 2, undefined, 5);
  check('A change based on an out-of-date value is refused (no silent overwrite)', r.status === 400 && /changed by someone else/.test(r.text), `${r.status} ${r.text.slice(0, 160)}`);
  r = await set('OUTPASS', 'RETURN_LATEST_TIME', '04:00');
  check('An Outpass return window that ends before it starts is refused', r.status === 400 && /earliest return time must be before/.test(r.text), `${r.status} ${r.text.slice(0, 160)}`);
  r = await set('OUTPASS', 'NOT_A_SETTING', 1);
  check('An unknown setting is refused', r.status === 404, `${r.status} ${r.text.slice(0, 120)}`);
  check('Refused changes left no trace in the settings or the audit',
    (await q(`select count(*)::int n from app_settings_audit`))[0].n === auditBefore && (await q(`select setting_value v from mr_system_settings where setting_key='HOLIDAY_DEDUCTION_DAYS'`))[0].v === mrDb.HOLIDAY_DEDUCTION_DAYS);

  // ── 3. Old admin pages no longer change settings ──────────────────────
  const mrAdmin = (await call(MR, 'POST', '/api/staff/login', { body: { userName: 'OF02', password: PW, role: 'ADMIN' } })).json.token;
  r = await call(MR, 'PUT', '/api/admin/settings/holiday-deduction', { token: mrAdmin, body: { deductionDays: 0 } });
  check('Mess Reduction admin can no longer change the deduction (410, points to GCES Office)', r.status === 410 && /GCES Office/.test(r.text), `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(MR, 'PUT', '/api/admin/settings/reminder-offset', { token: mrAdmin, body: { reminderDays: 9 } });
  check('Mess Reduction admin can no longer change the reminder (410)', r.status === 410, `${r.status}`);
  check('Nothing was changed by those attempts', (await q(`select setting_value v from mr_system_settings where setting_key='HOLIDAY_DEDUCTION_DAYS'`))[0].v === mrDb.HOLIDAY_DEDUCTION_DAYS);

  // ── 4. Mess Reduction follows the Office: deduction and daily limit ───
  const deductionBefore = Number(original['MESS_REDUCTION/HOLIDAY_DEDUCTION_DAYS']);
  const approvedBefore = await q(`select form_id, total_holidays::int n from mr_reduction_form where current_status='Approved' order by form_id`);
  const nov0 = (await call(GH, 'GET', '/api/office/mess-billing/2026/11', O())).json.data;
  const dec0 = (await call(GH, 'GET', '/api/office/mess-billing/2026/12', O())).json.data;
  const mrOffice = (await call(MR, 'POST', '/api/staff/login', { body: { userName: 'OF02', password: PW, role: 'Office' } })).json.token;
  const officeReport0 = await call(MR, 'GET', '/api/hostelStaff/staff/office/report-data', { token: mrOffice });

  r = await set('MESS_REDUCTION', 'HOLIDAY_DEDUCTION_DAYS', 2, 'Deduction reduced to 2 days from January (E2E)', deductionBefore);
  check('Office changes the deduction from 3 to 2 days', r.status === 200 && r.json.data.value === '2' && r.json.data.lastChangedByName, `${r.status} ${r.text.slice(0, 200)}`);
  r = await set('MESS_REDUCTION', 'DAILY_SUBMISSION_LIMIT', 1, 'One request per day during the exam period (E2E)');
  check('Office sets the daily request limit to 1 (a new setting; it was fixed at 3 in code)', r.status === 200 && r.json.data.value === '1', `${r.status} ${r.text.slice(0, 200)}`);
  r = await call(MR, 'GET', '/api/admin/settings', { token: mrAdmin });
  check('Mess Reduction shows the new values at once (no restart)', r.status === 200 && r.json.deductionDays === 2 && r.json.dailySubmissionLimit === 1, r.text.slice(0, 200));

  // A first year who has never used Mess Reduction.
  const reg = '830127104262';
  const g = await ghLogin(reg, reg);
  if (g.status === 200 && g.json.token) {
    await call(GH, 'POST', '/api/auth/onboarding/complete', { token: g.json.token, body: { name: 'E2E Joiner Karthi', gender: 'MALE', email: 'joiner3@test.local', newPassword: PW, confirmPassword: PW, phoneNumber: testPhone('joiner3@test.local') } });
  }
  r = await call(MR, 'POST', '/api/auth/login', { body: { identifier: reg, password: PW } });
  check('The student signs in to Mess Reduction', r.status === 200 && r.json.token, `${r.status} ${r.text.slice(0, 120)}`);
  const stu = r.json.token; const sid = r.json.studentId || (r.json.student && r.json.student.studentId);
  await call(MR, 'POST', '/api/student/complete-profile', { token: stu, body: { phoneNo: '9876501262', rollNo: '27CS262' } });
  const form = (from, to, arrival) => ({ year: 1, roomNo: 102, leaveDate: from, leaveTime: '08:00', toDate: to, arrivalDate: arrival, arrivalTime: '18:00', reason: 'E2E: going home (central settings)' });
  const staff = async (who, role) => (await call(MR, 'POST', '/api/staff/login', { body: { userName: who, password: PW, ...(role ? { role } : {}) } })).json.token;
  const dw = await staff('DW01');

  const formsOf = () => q(`select f.form_id, f.current_status s, f.total_holidays::int n, f.holiday_deduction_days k, f.leave_date::text l, f.to_date::text t, f.arrival_date::text a from mr_reduction_form f join mr_student_details d on d.student_id=f.student_id where trim(d.register_no)=$1 order by f.form_id`, [reg]);
  let forms = await formsOf();
  let fid2 = (forms.find((f) => f.s === 'Approved') || {}).form_id;
  if (!forms.length) {
    r = await call(MR, 'GET', `/api/student-form/limits/${sid}`, { token: stu });
    check('The student is told the daily limit set in the Office', r.status === 200 && r.json.dailySubmissionLimit === 1 && r.json.limitReached === false, r.text.slice(0, 200));
    r = await call(MR, 'POST', `/api/student-form/StudentForm/${sid}`, { token: stu, body: form('2026-12-22', '2026-12-26', '2026-12-27') });
    check('The student submits a request for 22 to 26 Dec', r.status === 200 || r.status === 201, `${r.status} ${r.text.slice(0, 160)}`);
    forms = await formsOf();
  }
  const first = forms[0];
  // Leave 22, arrive 27: 23 to 26 Dec in between (4), minus 2 = 2 (1 with the old setting of 3).
  // (In the fixture it was stored the old way, 5 - 2 = 3, so its deduction of 2 is worked out from that.)
  check('Its reduced days use the Office deduction: 4 days between leaving and arrival minus 2 = 2', first && lib.mrDeduction(first) === 2 && lib.mrReducedDates(first).length === 2, JSON.stringify(first));
  if (!fid2) {
    const pending = forms.find((f) => /^Pending/.test(f.s));
    if (pending) {
      r = await call(MR, 'PATCH', `/api/hostelStaff/staff/deputyWarden/${pending.form_id}/reject`, { token: dw, body: { rejectReason: 'Please change the dates (E2E)' } });
      check('The deputy warden rejects it (dates to be changed)', r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
    }
    r = await call(MR, 'GET', `/api/student-form/limits/${sid}`, { token: stu });
    check('The student is told the Office limit is reached for today', r.status === 200 && r.json.dailySubmissionLimit === 1 && r.json.limitReached === true, r.text.slice(0, 200));
    r = await call(MR, 'POST', `/api/student-form/StudentForm/${sid}`, { token: stu, body: form('2026-12-21', '2026-12-26', '2026-12-27') });
    check('A second request the same day is refused by the Office limit of 1', r.status >= 400 && /maximum limit of 1 /.test(r.text), `${r.status} ${r.text.slice(0, 200)}`);
    r = await set('MESS_REDUCTION', 'DAILY_SUBMISSION_LIMIT', 2, 'Allow two requests a day again (E2E)', 1);
    check('Office raises the limit to 2', r.status === 200, r.status);
    r = await call(MR, 'POST', `/api/student-form/StudentForm/${sid}`, { token: stu, body: form('2026-12-21', '2026-12-26', '2026-12-27') });
    check('The same request is now accepted', r.status === 200 || r.status === 201, `${r.status} ${r.text.slice(0, 200)}`);
    fid2 = r.json && r.json.formId;
    for (const [who, role, stage] of [['DW01', null, 'deputyWarden'], ['WD01', 'Warden', 'warden'], ['OF02', 'Office', 'office']]) {
      const tk = await staff(who, role);
      if (stage === 'office') await lib.mrOfficeVerify(tk, fid2);
      r = await call(MR, 'PATCH', `/api/hostelStaff/staff/${stage}/${fid2}?action=Approve`, { token: tk });
      check(`${who} approves at the ${stage} stage`, r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
    }
  }
  const st2 = (await q(`select total_holidays::int n, holiday_deduction_days k, leave_date::text l, to_date::text t, arrival_date::text a, current_status s from mr_reduction_form where form_id=$1`, [fid2]))[0];
  // Leave 21, arrive 27: 22 to 26 Dec in between (5), minus 2 = 3.
  check('The approved request reduces 5 days between leaving and arrival minus 2 = 3', st2.s === 'Approved' && lib.mrDeduction(st2) === 2 && lib.mrReducedDates(st2).length === 3, JSON.stringify(st2));

  // ── 5. Earlier requests and finalized bills are not touched ───────────
  const approvedAfter = await q(`select form_id, total_holidays::int n from mr_reduction_form where current_status='Approved' and form_id = any($1) order by form_id`, [approvedBefore.map((a) => a.form_id)]);
  check(`Requests approved before the change keep their reduced days (${approvedBefore.length} requests)`, JSON.stringify(approvedAfter) === JSON.stringify(approvedBefore));
  const officeReport1 = await call(MR, 'GET', '/api/hostelStaff/staff/office/report-data', { token: mrOffice });
  if (officeReport0.status === 200 && officeReport1.status === 200) {
    const byId = (list) => Object.fromEntries((Array.isArray(list) ? list : list.data || []).map((f) => [f.formId, f.totalHolidays]));
    const a0 = byId(officeReport0.json); const a1 = byId(officeReport1.json);
    const same = Object.keys(a0).every((k) => a0[k] === a1[k]);
    check('The Mess Reduction office report shows the same days for earlier requests after the change', same, JSON.stringify(Object.keys(a0).filter((k) => a0[k] !== a1[k]).map((k) => `${k}:${a0[k]}->${a1[k]}`)));
    const approvedRows = await q(`select form_id, total_holidays n, holiday_deduction_days k, leave_date::text l, to_date::text t, arrival_date::text a from mr_reduction_form where current_status='Approved'`);
    const reportBad = Object.entries(a1).filter(([k, v]) => { const st = approvedRows.find((x) => String(x.form_id) === k); return st && lib.mrReducedDates(st).length !== v; });
    check('The office report shows the days the bill reduces for each approved request (leaving and arrival days billed)', !reportBad.length, JSON.stringify(reportBad));
  } else {
    check('Mess Reduction office report is reachable for the office', false, `${officeReport0.status} ${officeReport1.status}`);
  }
  const nov1 = (await call(GH, 'GET', '/api/office/mess-billing/2026/11', O())).json.data;
  check('The finalized November bill is unchanged by the setting change (same revision, nothing to review)',
    nov1.status === 'FINALIZED' && nov1.revision === nov0.revision && nov1.changesSinceFinalization.length === 0 && JSON.stringify(nov1.lines) === JSON.stringify(nov0.lines),
    `${nov1.status} rev ${nov0.revision}->${nov1.revision} changes ${nov1.changesSinceFinalization.length}`);
  const dec1 = (await call(GH, 'GET', '/api/office/mess-billing/2026/12', O())).json.data;
  const line = dec1.lines.find((l) => l.registerNo === reg);
  const span = []; for (let d = '2026-12-21'; d <= '2026-12-26'; d = addDays(d, 1)) span.push(d);
  const onCommon = span.slice(span.length - st2.n).filter((d) => dec1.config.commonReductionDates.includes(d)).length;
  check('The December mess bill reduces the student by the approved days (common dates counted once)', line && line.reductionDays === st2.n - onCommon, JSON.stringify(line && { red: line.reductionDays, approved: st2.n, onCommon }));
  const others = dec0.lines.filter((l) => l.registerNo !== reg);
  const moved = others.filter((b) => { const a = dec1.lines.find((x) => x.registerNo === b.registerNo); return !a || a.reductionDays !== b.reductionDays; });
  check(`Other students' December reductions did not move with the setting (${others.length} students)`, !moved.length, moved.map((m) => m.registerNo).join());

  // ── 6. Outpass follows the Office ─────────────────────────────────────
  // A CSE first year: FA01 and WD01 are the Outpass approvers for that department and year.
  r = await call(OP, 'POST', '/api/auth/login', { body: { role: 'student', username: '830127104261', password: PW } });
  const ops = r.json && r.json.token;
  check('A student signs in to Outpass', r.status === 200 && !!ops, `${r.status} ${r.text.slice(0, 120)}`);
  r = await call(OP, 'GET', '/api/requests/policy', { token: ops });
  check('Outpass reports the rules it applies (from the shared settings)', r.status === 200 && r.json.data.maxReturnDays === Number(original['OUTPASS/MAX_RETURN_DAYS']), r.text.slice(0, 200));
  r = await set('OUTPASS', 'MAX_RETURN_DAYS', 2, 'Shorter outpasses during the exam period (E2E)', original['OUTPASS/MAX_RETURN_DAYS']);
  check('Office limits outpasses to 2 days', r.status === 200, `${r.status} ${r.text.slice(0, 160)}`);
  r = await set('OUTPASS', 'RETURN_LATEST_TIME', '17:00', 'Earlier return during winter (E2E)', original['OUTPASS/RETURN_LATEST_TIME']);
  check('Office moves the latest return time to 17:00', r.status === 200, `${r.status} ${r.text.slice(0, 160)}`);
  r = await set('OUTPASS', 'REQUEST_COOLDOWN_SECONDS', 0, 'No wait between requests for this check (E2E)', original['OUTPASS/REQUEST_COOLDOWN_SECONDS']);
  check('Office turns the wait between requests off', r.status === 200, `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(OP, 'GET', '/api/requests/policy', { token: ops });
  check('Outpass shows the new rules at once', r.json.data.maxReturnDays === 2 && r.json.data.returnLatestTime === '17:00' && r.json.data.requestCooldownSeconds === 0, JSON.stringify(r.json.data));
  // Outpass dates from tomorrow (hostel time), so the run never asks for a time already past.
  const opDay = (n) => { const d = new Date(Date.now() + 5.5 * 3600 * 1000); d.setUTCDate(d.getUTCDate() + 1 + n); return d.toISOString().slice(0, 10); };
  const op = (from, to) => ({ room: '101', dest: 'Salem', fromDate: from, toDate: to, travel: 'Bus', parentPhone: '9876501234', reason: 'E2E central settings', requestType: 'emergency' });
  r = await call(OP, 'POST', '/api/requests', { token: ops, body: op(`${opDay(0)}T10:00`, `${opDay(3)}T16:00`) });
  check('A 3-day outpass is refused under the 2-day rule, with the Office values in the message', r.status === 400 && /within 2 days/.test(r.text) && /5:00 PM/.test(r.text), `${r.status} ${r.text.slice(0, 200)}`);
  r = await call(OP, 'POST', '/api/requests', { token: ops, body: op(`${opDay(0)}T10:00`, `${opDay(1)}T17:30`) });
  check('A return at 17:30 is refused under the 17:00 rule', r.status === 400, `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(OP, 'POST', '/api/requests', { token: ops, body: op(`${opDay(0)}T10:00`, `${opDay(1)}T16:30`) });
  check('A 2-day outpass returning at 16:30 is accepted', r.status === 200 || r.status === 201, `${r.status} ${r.text.slice(0, 200)}`);
  r = await set('OUTPASS', 'REQUEST_COOLDOWN_SECONDS', 600, 'Ten minutes between requests (E2E)', 0);
  r = await call(OP, 'POST', '/api/requests', { token: ops, body: op(`${opDay(2)}T10:00`, `${opDay(2)}T16:00`) });
  check('With a 10-minute wait set in the Office, an immediate second request is refused', r.status === 400 && /Please wait/.test(r.text) && r.json.remainingSeconds > 60, `${r.status} ${r.text.slice(0, 160)}`);

  // ── 7. Restore and review the history ─────────────────────────────────
  for (const [k, v] of Object.entries(original)) {
    const [app, key] = k.split('/');
    const cur = (await call(GH, 'GET', '/api/office/app-settings', O())).json.data.settings.find((x) => x.app === app && x.key === key);
    if ((cur.value ?? cur.defaultValue) !== v) {
      r = await set(app, key, v, 'Restored after the end-to-end check (E2E)', cur.value ?? cur.defaultValue);
      check(`Office restores ${key} to ${v}`, r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
    }
  }
  r = await call(GH, 'GET', '/api/office/app-settings/history?limit=50', O());
  const hist = r.json.data;
  fs.writeFileSync(`${EV}/history.json`, JSON.stringify(hist, null, 2));
  const mine = hist.filter((h) => /\(E2E\)/.test(h.reason));
  check('Every change is in the history with who made it, why, and the old and new values',
    mine.length >= 10 && mine.every((h) => h.actorName && h.reason && h.newValue !== undefined && 'oldValue' in h), `${mine.length} entries`);
  const after = (await call(GH, 'GET', '/api/office/app-settings', O())).json.data;
  fs.writeFileSync(`${EV}/overview_after.json`, JSON.stringify(after, null, 2));
  check('All settings are back to their starting values', after.settings.every((x) => (x.value ?? x.defaultValue) === original[`${x.app}/${x.key}`]));
  await db.end();
  summary();
})().catch(async (e) => { console.error(e); process.exitCode = 1; try { await db.end(); } catch {} });
