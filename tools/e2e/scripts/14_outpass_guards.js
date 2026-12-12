// Outpass guards added during the manual analysis: approval before gate exit, QR ownership, parent-stage-only calls.
const { OP, call, check, loadState, summary } = require('./lib');
// The next weekday after today (IST), as Outpass allows weekend and emergency outpasses to start Mon-Fri only.
const nextWeekday = () => { const d = new Date(Date.now() + 5.5 * 3600e3); do { d.setUTCDate(d.getUTCDate() + 1); } while ([0, 6].includes(d.getUTCDay())); return d.toISOString().slice(0, 10); };
const dayAfter = (iso) => { const d = new Date(iso + 'T00:00:00Z'); d.setUTCDate(d.getUTCDate() + 1); return d.toISOString().slice(0, 10); };
(async () => {
  const s = loadState(); const PW = s.PW;
  const login = async (role, username) => (await call(OP, 'POST', '/api/auth/login', { body: { role, username, password: PW } })).json?.token;
  const stu = await login('student', s.student.reg), other = await login('student', '830101104002');
  const wd = await login('warden', 'WD01'), ctl = await login('controller', 'WD01');
  check('Student, a second student, the warden and the controller sign in', stu && other && wd && ctl);
  // Outpass makes a student wait between requests (Office setting); wait like the student would.
  const submit = async (body) => {
    for (let i = 0; i < 3; i++) {
      const res = await call(OP, 'POST', '/api/requests', { token: stu, body });
      if (!(res.status === 400 && res.json && res.json.remainingSeconds)) return res;
      console.log(`      (Outpass wait between requests: ${res.json.remainingSeconds}s)`);
      await new Promise((ok) => setTimeout(ok, (res.json.remainingSeconds + 1) * 1000));
    }
    throw new Error('still asked to wait');
  };
  let r = await submit( { room: '101', dest: 'Trichy', fromDate: `${nextWeekday()}T17:30`, toDate: `${dayAfter(nextWeekday())}T17:00`, travel: 'Bus', parentPhone: '9876501234', reason: 'E2E guard test', requestType: 'weekend' });
  const req = r.json && (r.json.request || r.json.data || r.json);
  check('Student creates a new weekend outpass (pending warden)', (r.status === 200 || r.status === 201) && req && req.requestId, `${r.status} ${r.text.slice(0, 200)}`);
  r = await call(OP, 'POST', '/api/qr/mark-out', { token: wd, body: { requestId: req.requestId } });
  check('The gate cannot mark out a pending outpass', r.status === 400 && /not approved/i.test(r.text), `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(OP, 'POST', `/api/controller/record-call-outcome/${req.id}`, { token: ctl, body: { outcome: 'ANSWERED_VERIFIED' } });
  check('The controller cannot "verify by parent call" a request still waiting for the warden', r.status === 400, `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(OP, 'POST', `/api/controller/call-again/${req.id}`, { token: ctl, body: {} });
  check('The controller cannot start a parent call before faculty and warden approval', r.status === 400, `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(OP, 'GET', `/api/qr/outpass/${req.id}/qr`, { token: stu });
  check('No QR is issued for a pending outpass', r.status === 409, `${r.status} ${r.text.slice(0, 160)}`);
  r = await call(OP, 'GET', `/api/qr/outpass/${s.op.requestId}/qr`, { token: stu });
  check('The owner gets the QR of an approved outpass', r.status === 200 && r.json.qrToken, `${r.status}`);
  r = await call(OP, 'GET', `/api/qr/outpass/${s.op.requestId}/qr`, { token: other });
  check('Another student cannot get that QR (404)', r.status === 404, `${r.status}`);
  r = await call(OP, 'GET', `/api/qr/outpass/${s.op.requestId}/qr`, { token: wd });
  check('The warden can open it', r.status === 200, `${r.status}`);
  summary();
})();
