// Part 1b: the students' first-time setup (staff complete theirs in part 1).
const { GH, call, check, loadState, saveState, summary, ghLogin, testPhone } = require('./lib');

(async () => {
  const state = loadState();
  const PW = state.PW;
  state.student = { id: null, reg: '830101104001' };
  const people = [
    ['830101104001', 'Student One', 'student1@test.local', 'MALE'],
    ['830101104002', 'Student Two', 'student2@test.local', 'MALE']
  ];
  for (const [id, name, email, gender] of people) {
    const first = await ghLogin(id, id);
    const temp = first.json && first.json.token;
    if (!temp) { check(`${id} default-password login`, false, `${first.status} ${first.text.slice(0, 150)}`); continue; }
    // The hostel office reaches students on their mobile number, so first-time setup needs one.
    let r = await call(GH, 'POST', '/api/auth/onboarding/complete', { token: temp, body: { name, gender, email, newPassword: PW, confirmPassword: PW } });
    check(`${id}: first-time setup without a mobile number is refused`, r.status === 400 && /mobile/i.test(r.text), `${r.status} ${r.text.slice(0, 120)}`);
    r = await call(GH, 'POST', '/api/auth/onboarding/complete', { token: temp, body: { name, gender, email, newPassword: PW, confirmPassword: PW, phoneNumber: '12345' } });
    check(`${id}: an invalid mobile number is refused`, r.status === 400 && /10-digit/.test(r.text), `${r.status} ${r.text.slice(0, 120)}`);
    r = await call(GH, 'POST', '/api/auth/onboarding/complete', { token: temp, body: { name, gender, email, newPassword: PW, confirmPassword: PW, phoneNumber: '+91 ' + testPhone(id) } });
    check(`${id} completes first-time setup`, r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
    if (id === '830101104001' && r.json && r.json.user) state.student.id = r.json.user.id;
  }
  saveState(state);
  summary();
})().catch((e) => { console.error(e); process.exitCode = 1; });
