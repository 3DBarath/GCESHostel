const { OP, call, check, loadState, saveState, summary } = require('./lib');
// The next weekday after today (IST), as Outpass allows weekend and emergency outpasses to start Mon-Fri only.
const nextWeekday = () => { const d = new Date(Date.now() + 5.5 * 3600e3); do { d.setUTCDate(d.getUTCDate() + 1); } while ([0, 6].includes(d.getUTCDay())); return d.toISOString().slice(0, 10); };
const dayAfter = (iso) => { const d = new Date(iso + 'T00:00:00Z'); d.setUTCDate(d.getUTCDate() + 1); return d.toISOString().slice(0, 10); };
(async () => {
  const s = loadState(); const PW = s.PW; s.op = {};
  const login = (role, username, password) => call(OP, 'POST', '/api/auth/login', { body: { role, username, password } });
  let r = await login('student', s.student.reg, PW);
  check('Student signs in to Outpass with central password', r.status === 200 && r.json.token, `${r.status} ${r.text.slice(0, 200)}`);
  s.op.stu = r.json && r.json.token;
  r = await login('student', s.student.reg, s.student.reg);
  check('Outpass rejects student default password', r.status === 401, `${r.status} ${r.text.slice(0, 100)}`);
  r = await login('faculty', 'FA01', PW);
  check('FA01 signs in to Outpass as faculty advisor', r.status === 200 && r.json.token, `${r.status} ${r.text.slice(0, 250)}`);
  s.op.fa = r.json && r.json.token;
  r = await login('warden', 'FA01', PW);
  // A person with one Outpass responsibility always gets that one; one with several is refused a role they lack.
  check('FA01 cannot claim warden (refused, or given only the faculty advisor session)',
    r.status === 403 || r.status === 409 || (r.status === 200 && r.json.user.outpassRole === 'FACULTY_ADVISOR' && r.json.user.role !== 'warden'),
    `${r.status} ${r.json && r.json.user ? r.json.user.outpassRole + '/' + r.json.user.role : r.text.slice(0, 200)}`);
  r = await login('warden', 'WD01', PW);
  check('WD01 signs in as warden', r.status === 200 && r.json.token, `${r.status} ${r.text.slice(0, 250)}`);
  s.op.wd = r.json && r.json.token;
  r = await login('controller', 'WD01', PW);
  check('WD01 signs in as controller (second role)', r.status === 200 && r.json.token, `${r.status} ${r.text.slice(0, 250)}`);
  s.op.ctl = r.json && r.json.token;
  r = await login('warden', 'DW01', PW);
  check('DW01 (MR only) refused by Outpass', r.status === 403, `${r.status} ${r.text.slice(0, 200)}`);
  r = await login('warden', 'NA01', PW);
  check('NA01 refused by Outpass', r.status === 403, `${r.status} ${r.text.slice(0, 200)}`);
  r = await login('warden', 'WD01', 'bad-password');
  check('Wrong central password refused', r.status === 401, `${r.status} ${r.text.slice(0, 100)}`);
  r = await call(OP, 'POST', '/api/admin/login', { body: { username: 'x', password: 'y' } });
  check('Outpass local admin login disabled (managed centrally)', r.status >= 400, `${r.status} ${r.text.slice(0, 150)}`);
  r = await call(OP, 'GET', '/api/auth/me', { token: s.op.wd });
  check('Outpass /me shows real person', r.status === 200 && /WD01|Warden One/.test(r.text), `${r.status} ${r.text.slice(0, 250)}`);

  // Request: emergency (faculty + warden), next weekday 10:00 -> the day after, 17:00
  const out = nextWeekday();
  const body = { room: '101', dest: 'Salem', fromDate: `${out}T10:00`, toDate: `${dayAfter(out)}T17:00`, travel: 'Bus', parentPhone: '9876501234', reason: 'E2E family function', requestType: 'emergency' };
  r = await call(OP, 'POST', '/api/requests', { token: s.op.stu, body });
  check('Student creates emergency outpass', r.status === 200 || r.status === 201, `${r.status} ${r.text.slice(0, 300)}`);
  const req = r.json && (r.json.request || r.json.data || r.json);
  const id = req && (req.id || req._id);
  s.op.reqId = id; s.op.requestId = req && req.requestId; saveState(s);
  console.log('      request', id, req && req.status, req && req.currentApprovalStage);
  r = await call(OP, 'PATCH', `/api/requests/${id}/action`, { token: s.op.wd, body: { action: 'approve' } });
  check('Warden cannot skip faculty stage', r.status === 400 || r.status === 403, `${r.status} ${r.text.slice(0, 150)}`);
  r = await call(OP, 'PATCH', `/api/requests/${id}/action`, { token: s.op.wd, body: { action: 'parent_approved' } });
  check('Parent stage cannot be recorded early', r.status === 400, `${r.status} ${r.text.slice(0, 150)}`);
  r = await call(OP, 'GET', '/api/requests/faculty', { token: s.op.fa });
  check('FA01 sees request in queue', r.status === 200 && r.text.includes(String(id)), `${r.status} ${r.text.slice(0, 200)}`);
  r = await call(OP, 'PATCH', `/api/requests/${id}/action`, { token: s.op.fa, body: { action: 'approve' } });
  check('FA01 approves', r.status === 200, `${r.status} ${r.text.slice(0, 200)}`);
  r = await call(OP, 'PATCH', `/api/requests/${id}/action`, { token: s.op.wd, body: { action: 'approve' } });
  check('WD01 (warden) approves', r.status === 200, `${r.status} ${r.text.slice(0, 200)}`);
  r = await call(OP, 'PATCH', `/api/requests/${id}/action`, { token: s.op.wd, body: { action: 'parent_approved' } });
  check('WD01 records parent approval', r.status === 200, `${r.status} ${r.text.slice(0, 200)}`);
  r = await call(OP, 'GET', '/api/requests/student', { token: s.op.stu });
  const mine = r.json && (Array.isArray(r.json) ? r.json : (r.json.requests || r.json.data || []));
  const got = Array.isArray(mine) && mine.find((x) => String(x.id || x._id) === String(id));
  check('Student sees final approval', !!got && /approved/i.test(String(got.status)), `${r.status} ${got ? got.status + ' ' + got.currentApprovalStage : r.text.slice(0, 200)}`);
  console.log('      approvals:', got && JSON.stringify({ fa: got.facultyApprovedBy || got.facultyActionBy, wd: got.wardenApprovedBy || got.staffActionBy }));
  summary();
})().catch((e) => { console.error(e); process.exitCode = 1; });
