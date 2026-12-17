// Part 1: Office creates staff with application responsibilities, a student is
// added, and everyone completes first-time setup in GCESHostel.
const { GH, MR, OP, call, check, saveState, summary, ghLogin, testPhone } = require('./lib');

const PW = 'Own@Pass123';

async function onboard(id, name, email, gender = 'MALE') {
  const first = await ghLogin(id, id); // default password = ID
  if (!first.json || !first.json.token) return { ok: false, detail: `default login ${first.status} ${first.text.slice(0, 120)}` };
  const r = await call(GH, 'POST', '/api/auth/onboarding/complete', {
    token: first.json.token,
    body: { name, gender, email, newPassword: PW, confirmPassword: PW, phoneNumber: testPhone(id) }
  });
  return { ok: r.status === 200, detail: `${r.status} ${r.text.slice(0, 160)}` };
}

(async () => {
  const state = { PW };

  // --- Office admin signs in to GCESHostel (as GCESOffice does)
  const office = await ghLogin('OFF001', 'Office@123');
  check('GCESHostel: Office admin login', office.json && office.json.token, `${office.status}`);
  state.officeToken = office.json.token;
  const dev = await ghLogin('DEV001', 'DevAdmin@123');
  check('GCESHostel: dev admin login', dev.json && dev.json.token, `${dev.status}`);
  state.devToken = dev.json.token;

  // --- Access catalog (drives the Office "Application access" editor)
  const cat = await call(GH, 'GET', '/api/admin/manage/app-access/catalog', { token: state.officeToken });
  const apps = cat.json && cat.json.data && cat.json.data.apps;
  check('Catalog lists OUTPASS and MESS_REDUCTION', apps && apps.map((a) => a.app).join(',') === 'OUTPASS,MESS_REDUCTION', `${cat.status}`);

  // --- Invalid responsibilities are rejected before anything is written
  const bad = await call(GH, 'POST', '/api/admin/manage/staffs', {
    token: state.officeToken,
    body: { id: 'BAD01', name: 'Bad Scope', role: 'STAFF_NORMAL', gender: 'MALE', appRoles: [{ app: 'MESS_REDUCTION', role: 'DEPUTY_WARDEN', year: 1 }] }
  });
  check('Deputy warden without hostel (gender) is rejected', bad.status >= 400 && bad.status < 500, `${bad.status} ${bad.text.slice(0, 120)}`);
  const badList = await call(GH, 'GET', '/api/admin/manage/staffs', { token: state.officeToken });
  check('Rejected staff was not created', !JSON.stringify(badList.json).includes('BAD01'));

  // --- Staff with responsibilities
  const staff = [
    { id: 'FA01', name: 'Faculty Advisor One', role: 'STAFF_NORMAL', gender: 'FEMALE', department: 'CSE', email: 'fa01@test.local',
      appRoles: [{ app: 'OUTPASS', role: 'FACULTY_ADVISOR', department: 'CSE', year: 1 }] },
    { id: 'WD01', name: 'Warden One', role: 'STAFF_WARDEN', gender: 'MALE', email: 'wd01@test.local',
      appRoles: [{ app: 'OUTPASS', role: 'WARDEN', year: 1 }, { app: 'OUTPASS', role: 'CONTROLLER' },
                 { app: 'MESS_REDUCTION', role: 'WARDEN', year: 0 }] },
    { id: 'DW01', name: 'Deputy Warden One', role: 'STAFF_WARDEN', gender: 'MALE', email: 'dw01@test.local',
      appRoles: [{ app: 'MESS_REDUCTION', role: 'DEPUTY_WARDEN', gender: 'MALE', year: 1 }] },
    { id: 'OF02', name: 'Office Clerk Two', role: 'STAFF_NORMAL', gender: 'FEMALE', email: 'of02@test.local',
      appRoles: [{ app: 'MESS_REDUCTION', role: 'OFFICE' }, { app: 'MESS_REDUCTION', role: 'ADMIN' }] },
    { id: 'NA01', name: 'No Access Staff', role: 'STAFF_NORMAL', gender: 'MALE', email: 'na01@test.local', appRoles: [] }
  ];
  // The office gives only ID, role, gender, department and responsibilities; the person
  // sets their own name, email, mobile number and password at first sign-in.
  const noGender = await call(GH, 'POST', '/api/admin/manage/staffs', { token: state.officeToken, body: { id: 'BAD02', role: 'STAFF_NORMAL', appRoles: [] } });
  check('Staff without a gender is refused', noGender.status === 400 && /gender/i.test(noGender.text), `${noGender.status} ${noGender.text.slice(0, 120)}`);
  for (const s of staff) {
    const { name, email, ...officeFields } = s;
    const r = await call(GH, 'POST', '/api/admin/manage/staffs', { token: state.officeToken, body: officeFields });
    check(`Office adds staff ${s.id} with ${s.appRoles.length} responsibilities`, r.status === 200 && r.json && r.json.success !== false, `${r.status} ${r.text.slice(0, 160)}`);
  }
  const list = await call(GH, 'GET', '/api/admin/manage/staffs', { token: state.officeToken });
  const rows = (list.json && (list.json.data?.staffs || list.json.data || list.json.staffs)) || [];
  const wd = rows.find((x) => x.id === 'WD01');
  check('Staff list shows WD01 with 3 app roles, no name or email yet', wd && wd.appRoles && wd.appRoles.length === 3 && !wd.name && !wd.email, JSON.stringify(wd));
  check('New staff are flagged "first sign-in pending"', wd && wd.profileComplete === false);

  // --- Student (added by the dev admin, as students are managed by HEAD)
  // Sequence numbers 001 and 002 of CSE first year become register numbers 830101104001 and 830101104002.
  for (const seq of ['001', '002']) {
    const st = await call(GH, 'POST', '/api/admin/manage/add-single', { token: state.devToken, body: { id: seq, name: '', dept: 'CSE', year: 1, gender: 'MALE' } });
    check(`Student with sequence ${seq} added`, st.status === 200 && st.text.includes('830101104' + seq), `${st.status} ${st.text.slice(0, 160)}`);
  }
  const typo = await call(GH, 'POST', '/api/admin/manage/add-single', { token: state.devToken, body: { id: '8301011040030', name: '', dept: 'CSE', year: 1, gender: 'MALE' } });
  check('A 13-digit register number (typo) is refused, not replaced by a generated one', typo.status === 400 && /not a register number/.test(typo.text), `${typo.status} ${typo.text.slice(0, 160)}`);

  // --- Before first-time setup, the other apps refuse the default password
  const mrEarly = await call(MR, 'POST', '/api/staff/login', { body: { userName: 'DW01', password: 'DW01' } });
  check('MR refuses staff who have not completed first-time setup', mrEarly.status === 403 && /first-time setup/.test(mrEarly.text), `${mrEarly.status} ${mrEarly.text.slice(0, 140)}`);
  const opEarly = await call(OP, 'POST', '/api/auth/login', { body: { role: 'faculty', username: 'FA01', password: 'FA01' } });
  check('Outpass refuses staff who have not completed first-time setup', opEarly.status >= 400 && /first-time setup/i.test(opEarly.text), `${opEarly.status} ${opEarly.text.slice(0, 140)}`);

  // --- First-time setup in GCESHostel (own password)
  const firstDw = await ghLogin('DW01', 'DW01');
  const form = await call(GH, 'GET', '/api/auth/onboarding/form', { token: firstDw.json && firstDw.json.token });
  check('Setup form for staff asks no gender', form.status === 200 && form.json.kind === 'STAFF' && form.json.askGender === false, `${form.status} ${form.text.slice(0, 120)}`);
  for (const s of staff) {
    // Staff send the other gender on purpose: the one the office set must stay.
    const r = await onboard(s.id, s.name, s.email, s.gender === 'MALE' ? 'FEMALE' : 'MALE');
    check(`${s.id} completes first-time setup`, r.ok, r.detail);
  }
  const after = await call(GH, 'GET', '/api/admin/manage/staffs', { token: state.officeToken });
  const wd2 = ((after.json && (after.json.data?.staffs || after.json.data)) || []).find((x) => x.id === 'WD01');
  check('After setup WD01 has the name and email they gave, and the gender the office set', wd2 && wd2.name === 'Warden One' && wd2.email === 'wd01@test.local' && wd2.gender === 'MALE', JSON.stringify(wd2 && { name: wd2.name, email: wd2.email, gender: wd2.gender }));

  saveState(state);
  summary();
})().catch((e) => { console.error(e); process.exitCode = 1; });
