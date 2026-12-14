// Part 2: Mess Reduction with central identities.
const { MR, call, check, loadState, saveState, summary } = require('./lib');
const day = (n) => { const d = new Date(); d.setDate(d.getDate() + n); return d.toISOString().slice(0, 10); };

(async () => {
  const s = loadState(); const PW = s.PW; s.mr = {};
  const staffLogin = (body) => call(MR, 'POST', '/api/staff/login', { body });

  // Staff sign-in with central staff ID + password
  let r = await staffLogin({ userName: 'DW01', password: 'wrong-pass' });
  check('MR rejects wrong central password', r.status === 401 || r.status === 403 || r.status === 400, `${r.status} ${r.text.slice(0, 120)}`);
  r = await staffLogin({ userName: 'deputyWarden1', password: 'deputyWarden1' });
  check('MR rejects legacy position login (no shared accounts)', r.status >= 400, `${r.status} ${r.text.slice(0, 120)}`);
  r = await staffLogin({ userName: 'DW01', password: PW });
  check('DW01 signs in to MR as deputy warden position', r.status === 200 && r.json.role === 'DeputyWarden', `${r.status} ${r.text.slice(0, 200)}`);
  check('MR login gives the position scope (hostel, year) and label, not just a name',
    !!r.json && ['MALE', 'FEMALE'].includes(r.json.gender) && Number.isInteger(r.json.year)
      && /^Deputy Warden - (Boys|Girls) hostel, Year [1-4]$/.test(r.json.positionLabel || ''), `${r.text.slice(0, 300)}`);
  s.mr.dw = r.json && r.json.token;
  if (s.mr.dw) {
    const v = await call(MR, 'GET', '/api/staff/validate', { token: s.mr.dw });
    check('MR validate returns the same scope', v.status === 200 && v.json.gender === r.json.gender && v.json.year === r.json.year
      && v.json.positionLabel === r.json.positionLabel, `${v.status} ${v.text.slice(0, 200)}`);
  }
  r = await call(MR, 'POST', '/api/auth/verify-hostel', { body: { registerNo: 'x', password: 'x' } });
  check('MR no longer passes hostel credentials through (verify-hostel removed)', r.status === 404 || r.status === 401 || r.status === 403 || r.status === 405, `${r.status} ${r.text.slice(0, 120)}`);
  r = await staffLogin({ userName: 'WD01', password: PW });
  check('WD01 signs in to MR as Warden', r.status === 200 && r.json.role === 'Warden', `${r.status} ${r.text.slice(0, 200)}`);
  s.mr.wd = r.json && r.json.token;
  r = await staffLogin({ userName: 'OF02', password: PW });
  check('OF02 (Office + Admin) must choose a position (409)', r.status === 409, `${r.status} ${r.text.slice(0, 300)}`);
  r = await staffLogin({ userName: 'OF02', password: PW, role: 'Office' });
  check('OF02 signs in as Office after choosing', r.status === 200 && r.json.role === 'Office', `${r.status} ${r.text.slice(0, 200)}`);
  s.mr.of = r.json && r.json.token;
  r = await staffLogin({ userName: 'OF02', password: PW, role: 'ADMIN' });
  check('OF02 signs in as Admin after choosing', r.status === 200 && r.json.role === 'ADMIN', `${r.status} ${r.text.slice(0, 200)}`);
  s.mr.adm = r.json && r.json.token;
  r = await staffLogin({ userName: 'NA01', password: PW });
  check('NA01 (no MR responsibility) is refused', r.status === 403, `${r.status} ${r.text.slice(0, 150)}`);
  r = await staffLogin({ userName: 'FA01', password: PW });
  check('FA01 (Outpass only) is refused by MR', r.status === 403, `${r.status} ${r.text.slice(0, 150)}`);
  r = await staffLogin({ userName: 'DW01', password: PW, role: 'Warden' });
  check('DW01 cannot claim Warden position', r.status === 403 || r.status === 409, `${r.status} ${r.text.slice(0, 150)}`);

  r = await call(MR, 'GET', '/api/staff/validate', { token: s.mr.dw });
  check('MR validate returns real person', r.status === 200 && r.json.staffId === 'DW01', `${r.status} ${r.text.slice(0, 200)}`);

  // Office admin cannot set passwords in MR
  r = await call(MR, 'GET', '/api/hostelStaff/staff/deputyWarden', { token: s.mr.wd });
  check('Warden token cannot use deputy-warden queue', r.status === 403, `${r.status} ${r.text.slice(0, 100)}`);

  // Student
  r = await call(MR, 'POST', '/api/auth/login', { body: { identifier: s.student.reg, password: s.student.reg } });
  check('MR rejects student default password after change', r.status >= 400, `${r.status} ${r.text.slice(0, 120)}`);
  r = await call(MR, 'POST', '/api/auth/login', { body: { identifier: s.student.reg, password: PW } });
  check('Student signs in to MR with central password', r.status === 200 && r.json.token, `${r.status} ${r.text.slice(0, 300)}`);
  console.log('      login body:', r.text.slice(0, 600));
  s.mr.stu = r.json && r.json.token; s.mr.studentId = r.json && (r.json.studentId || (r.json.student && r.json.student.studentId));
  saveState(s);
  summary();
})().catch((e) => { console.error(e); process.exitCode = 1; });
