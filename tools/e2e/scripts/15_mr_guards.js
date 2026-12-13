const { MR, call, check, summary, loadState, recordStudentRoom } = require('./lib');
const PW = 'Own@Pass123';
const day = (n) => { const d = new Date(); d.setDate(d.getDate() + n); return d.toISOString().slice(0, 10); };
(async () => {
  const state = loadState();
  // A form of another student: Student Two submits one through Mess Reduction if they have none.
  let other = await call(MR, 'POST', '/api/auth/login', { body: { identifier: '830101104002', password: PW } });
  check('Student Two signs in to Mess Reduction', other.status === 200 && other.json.token, `${other.status}`);
  const otok = other.json.token; const osid = other.json.studentId;
  await call(MR, 'POST', '/api/student/complete-profile', { token: otok, body: { phoneNo: '9876543211', rollNo: '' } });
  let otherForms = await call(MR, 'GET', `/api/student-form/StudentForm/${osid}`, { token: otok });
  let otherForm = Array.isArray(otherForms.json) && otherForms.json.length ? (otherForms.json[0].formId || otherForms.json[0].id) : null;
  if (!otherForm) {
    await recordStudentRoom('830101104002', PW, '103');
    const f = await call(MR, 'POST', `/api/student-form/StudentForm/${osid}`, { token: otok, body: { leaveDate: day(2), leaveTime: '08:00', arrivalDate: day(6), arrivalTime: '18:00', toDate: day(5), reason: 'E2E: second student' } });
    otherForm = f.json && (f.json.formId || f.json.id);
  }
  check("Student Two has a form (another student's form for the checks below)", !!otherForm, String(otherForm));
  let r = await call(MR, 'POST', '/api/auth/login', { body: { identifier: '830101104001', password: PW } });
  check('Student One signs in to Mess Reduction', r.status === 200 && r.json.token, `${r.status}`);
  const tok = r.json.token; const sid = r.json.studentId || (r.json.student && r.json.student.studentId);
  const own = Number(process.argv[2] || (state.mr && state.mr.formId));
  r = await call(MR, 'GET', `/api/student-form/StudentForm/${sid}/${own}/tracking`, { token: tok });
  check('Student can track their own form', r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
  r = await call(MR, 'GET', `/api/student-form/StudentForm/${sid}/${otherForm}/tracking`, { token: tok });
  check("Student cannot track another student's form (was an IDOR)", r.status === 404 || r.status === 403, `${r.status} ${r.text.slice(0, 120)}`);
  r = await call(MR, 'GET', `/api/student-form/sse/track?studentId=${osid}`, { token: tok });
  check("Student cannot open the live feed of another student", r.status === 401 || r.status === 403, `${r.status} ${r.text.slice(0, 120)}`);
  const ctl = new AbortController(); setTimeout(() => ctl.abort(), 2500);
  try {
    const res = await fetch(`${MR}/api/student-form/sse/track?studentId=${sid}`, { headers: { Authorization: `Bearer ${tok}` }, signal: ctl.signal });
    check('Student can open their own live feed', res.status === 200, `${res.status}`);
    ctl.abort();
  } catch (e) { check('Student can open their own live feed', false, e.message); }
  summary();
})().catch((e) => { console.error(e); process.exitCode = 1; });
