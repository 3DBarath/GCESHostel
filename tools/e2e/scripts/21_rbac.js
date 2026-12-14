// Role-based access, end to end (fixture copy only: it changes roles and account status of
// fixture students and adds one staff account). The Hostel Rep manages Dept. Rep and Mess
// Committee roles in their own hostel, a Dept. Rep manages Mess Committee roles in their own
// class, the developer administrator is unscoped, and the hostel office (STAFF_ADMIN) cannot
// change student roles; every change is logged.
const lib = require('./lib');
const { GH, MR, call, check, summary, ghLogin, clientIp } = lib;
const db = lib.db();
const q = async (t, p) => (await db.query(t, p)).rows;
const PW = 'Own@Pass123';
const as = (who, token, extra = {}) => ({ token, headers: { 'X-Forwarded-For': clientIp(who) }, ...extra });

(async () => {
  if (!/_e2e$/.test(lib.DB)) throw new Error('21_rbac.js changes accounts; run it only on an _e2e database');
  await db.connect();

  const off = (await ghLogin('OFF001', 'Office@123')).json.token;
  const O = (extra = {}) => as('OFF001', off, extra);
  const headReg = '830125104202';
  const headLogin = await ghLogin(headReg, PW);
  check('The Hostel Rep (HEAD) signs in', headLogin.status === 200, `${headLogin.status}`);
  const head = headLogin.json.token;
  const H = (extra = {}) => as(headReg, head, extra);
  const headId = (await q(`select id from users where register_number::text=$1`, [headReg]))[0].id;

  // A plain student of the same hostel who can sign in.
  let target = null;
  for (const row of await q(`select u.id, u.register_number::text reg from users u join students s on s.user_id=u.id
      where u.role='NONE' and u.is_enabled and s.gender='MALE' and u.register_number is not null order by u.register_number`)) {
    const l = await ghLogin(row.reg, PW);
    if (l.status === 200) { target = { ...row, token: l.json.token }; break; }
  }
  check('A plain student is available for the checks', !!target);
  if (!target) return summary();

  // ── Student roles cannot manage students ─────────────────────────────
  const refused = [
    ['add a student', 'POST', '/api/admin/manage/add-single', { body: { id: '830127104398', dept: 'CSE', year: 1, gender: 'MALE', joinedOn: '2026-12-01' } }],
    ['disable an account', 'POST', '/api/admin/manage/toggle-user-status', { body: { targetUserId: target.id, enabled: false, disableOption: 'UNTIL_CHANGED', reason: 'E2E' } }],
    ['edit student details', 'PUT', '/api/admin/manage/student/update', { body: { targetId: target.id, newYear: 4 } }],
    ['remove a student', 'DELETE', `/api/admin/manage/remove/${target.reg}?via=APP`, {}],
    ['disable a class', 'POST', '/api/admin/manage/disable-class', { body: { dept: 'CSE', year: 1, enabled: false } }],
    ['add staff', 'POST', '/api/admin/manage/staffs', { body: { id: 'E2ERBAC1', name: 'E2E', role: 'STAFF_NORMAL' } }],
    ['promote a year', 'PUT', '/api/admin/manage/students/promote-year', { body: { headId, fromYear: 1, toYear: 2 } }]
  ];
  for (const [what, method, path, extra] of refused) {
    const r = await call(GH, method, path, H(extra));
    check(`The Hostel Rep cannot ${what} (403)`, r.status === 403, `${r.status} ${r.text.slice(0, 120)}`);
  }
  const token = (await q(`select id, token_name from menu_tokens order by id limit 1`))[0];
  if (token) {
    const r = await call(GH, 'POST', '/api/update_token', H({ body: { id: target.id, tokenName: token.token_name, isToken: true, isAlwaysToken: false, tokenId: token.id } }));
    check("The Hostel Rep cannot change another student's tokens", r.status === 403, `${r.status} ${r.text.slice(0, 120)}`);
  }
  check('Nothing changed for the student', (await q(`select role, is_enabled from users where id=$1`, [target.id]))[0].role === 'NONE');
  let r = await call(GH, 'GET', '/api/admin/manage/students?page=0&size=5', H());
  check('The Hostel Rep still sees the student list (read only)', r.status === 200, `${r.status}`);

  // ── Scoped student-role assignment ───────────────────────────────────
  r = await call(GH, 'PUT', `/api/admin/manage/student/role?targetId=${target.id}&newRole=NORMAL`, H());
  check('The Hostel Rep makes a student of the same hostel Mess Committee', r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
  r = await call(GH, 'PUT', `/api/admin/manage/student/role?targetId=${target.id}&newRole=NONE`, H());
  check('The Hostel Rep revokes the Mess Committee role', r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
  r = await call(GH, 'PUT', `/api/admin/manage/student/role?targetId=${target.id}&newRole=HEAD`, H());
  check('The Hostel Rep cannot assign the Hostel Rep role directly (403)', r.status === 403, `${r.status} ${r.text.slice(0, 120)}`);
  const otherHostel = (await q(`select u.id from users u join students s on s.user_id=u.id where u.role='NONE' and u.is_enabled and s.gender='FEMALE' order by u.register_number limit 1`))[0];
  if (otherHostel) {
    r = await call(GH, 'PUT', `/api/admin/manage/student/role?targetId=${otherHostel.id}&newRole=NORMAL`, H());
    check('The Hostel Rep cannot give a role in the other hostel (403)', r.status === 403, `${r.status} ${r.text.slice(0, 120)}`);
  }

  // A Dept. Rep of a class with no rep yet, made by the Hostel Rep, manages NORMAL in that class.
  let repTarget = null;
  for (const row of await q(`select u.id, u.register_number::text reg, s.dept, s.year from users u join students s on s.user_id=u.id
      where u.role='NONE' and u.is_enabled and s.gender='MALE' and u.register_number is not null
        and not exists (select 1 from users r join students rs on rs.user_id=r.id
          where r.role='HEAD_DEPT' and rs.dept=s.dept and rs.year=s.year and rs.gender=s.gender)
      order by u.register_number`)) {
    const l = await ghLogin(row.reg, PW);
    if (l.status === 200) { repTarget = { ...row, token: l.json.token }; break; }
  }
  check('A student without a Dept. Rep is available', !!repTarget);
  if (repTarget) {
    r = await call(GH, 'PUT', `/api/admin/manage/student/role?targetId=${repTarget.id}&newRole=HEAD_DEPT`, H());
    check('The Hostel Rep makes the student Dept. Rep', r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
    const repLogin = await ghLogin(repTarget.reg, PW);
    const R = (extra = {}) => as(repTarget.reg, repLogin.json.token, extra);
    const classmate = (await q(`select u.id from users u join students s on s.user_id=u.id
        where u.role='NONE' and u.is_enabled and s.dept=$1 and s.year=$2 and s.gender='MALE' and u.id<>$3 order by u.register_number limit 1`,
      [repTarget.dept, repTarget.year, repTarget.id]))[0];
    check('A classmate is available for the Dept. Rep checks', !!classmate);
    if (classmate) {
      r = await call(GH, 'PUT', `/api/admin/manage/student/role?targetId=${classmate.id}&newRole=NORMAL`, R());
      check('The Dept. Rep makes a classmate Mess Committee', r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
      r = await call(GH, 'PUT', `/api/admin/manage/student/role?targetId=${classmate.id}&newRole=NONE`, R());
      check('The Dept. Rep revokes the Mess Committee role', r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
      r = await call(GH, 'PUT', `/api/admin/manage/student/role?targetId=${classmate.id}&newRole=HEAD_DEPT`, R());
      check('The Dept. Rep cannot create another Dept. Rep (403)', r.status === 403, `${r.status} ${r.text.slice(0, 120)}`);
      r = await call(GH, 'PUT', `/api/admin/manage/student/role?targetId=${classmate.id}&newRole=HEAD`, R());
      check('The Dept. Rep cannot assign the Hostel Rep role (403)', r.status === 403, `${r.status} ${r.text.slice(0, 120)}`);
    }
    const outsider = (await q(`select u.id from users u join students s on s.user_id=u.id
        where u.role='NONE' and u.is_enabled and s.gender='MALE' and (s.dept<>$1 or s.year<>$2) order by u.register_number limit 1`,
      [repTarget.dept, repTarget.year]))[0];
    if (outsider) {
      r = await call(GH, 'PUT', `/api/admin/manage/student/role?targetId=${outsider.id}&newRole=NORMAL`, R());
      check('The Dept. Rep cannot give a role outside their class (403)', r.status === 403, `${r.status} ${r.text.slice(0, 120)}`);
    }
    r = await call(GH, 'PUT', `/api/admin/manage/student/role?targetId=${repTarget.id}&newRole=NONE`, H());
    check('The Hostel Rep revokes the Dept. Rep role', r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
    check('Roles are restored after the scoped checks', (await q(`select role from users where id=$1`, [repTarget.id]))[0].role === 'NONE' &&
      (await q(`select role from users where id=$1`, [target.id]))[0].role === 'NONE');
  }

  // ── Transfer cannot reach staff or developer accounts ────────────────
  r = await call(GH, 'POST', '/api/admin/manage/transfer-access', H({ body: { currentHeadId: headId, targetUserId: 'DEV001', confirmation: 'TRANSFER ADMIN ACCESS' } }));
  check('The Hostel Rep cannot pass the role to the developer account', r.status >= 400 && r.status < 500 && !/Invalid request format/.test(r.text), `${r.status} ${r.text.slice(0, 120)}`);
  r = await call(GH, 'POST', '/api/admin/manage/transfer-access', H({ body: { currentHeadId: headId, targetUserId: 'OFF001', confirmation: 'TRANSFER ADMIN ACCESS' } }));
  check('The Hostel Rep cannot pass the role to the office account', r.status >= 400 && r.status < 500 && !/Invalid request format/.test(r.text), `${r.status} ${r.text.slice(0, 120)}`);
  check('The Hostel Rep keeps the role after refused transfers', (await q(`select role from users where id=$1`, [headId]))[0].role === 'HEAD');

  // A real hand-over still works, and moves the role rather than adding one.
  r = await call(GH, 'POST', '/api/admin/manage/transfer-access', H({ body: { currentHeadId: headId, targetUserId: target.id, confirmation: 'TRANSFER ADMIN ACCESS' } }));
  check('The Hostel Rep hands the role to a student of the same hostel', r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
  const roles = Object.fromEntries((await q(`select id, role from users where id = any($1)`, [[headId, target.id]])).map((x) => [x.id, x.role]));
  check('The role moved: old Hostel Rep is a student, the new one is Hostel Rep', roles[headId] === 'NONE' && roles[target.id] === 'HEAD', JSON.stringify(roles));
  const newHead = await ghLogin(target.reg, PW);
  r = await call(GH, 'POST', '/api/admin/manage/transfer-access', as(target.reg, newHead.json.token, { body: { currentHeadId: target.id, targetUserId: headId, confirmation: 'TRANSFER ADMIN ACCESS' } }));
  check('The new Hostel Rep hands it back', r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
  check('Roles are back as before', (await q(`select role from users where id=$1`, [headId]))[0].role === 'HEAD' &&
    (await q(`select role from users where id=$1`, [target.id]))[0].role === 'NONE');
  target.token = (await ghLogin(target.reg, PW)).json.token;

  // ── The office cannot change student roles; the developer administrator can ─
  for (const role of ['NORMAL', 'HEAD_DEPT', 'HEAD', 'NONE']) {
    r = await call(GH, 'PUT', `/api/admin/manage/student/role?targetId=${target.id}&newRole=${role}`, O());
    check(`The office cannot change a student role to ${role} (403)`, r.status === 403, `${r.status} ${r.text.slice(0, 120)}`);
  }
  check('The office changed nothing', (await q(`select role from users where id=$1`, [target.id]))[0].role === 'NONE');
  r = await call(GH, 'PUT', `/api/admin/manage/student/role?targetId=${target.id}&newRole=DEV_ADMIN`, O());
  check('The office cannot make a student a developer administrator', r.status === 400, `${r.status} ${r.text.slice(0, 120)}`);

  const devLogin = await ghLogin('DEV001', 'DevAdmin@123');
  const D = (extra = {}) => as('DEV001', devLogin.json.token, extra);
  r = await call(GH, 'PUT', `/api/admin/manage/student/role?targetId=${target.id}&newRole=NORMAL`, D());
  check('The developer administrator makes the student Mess Committee', r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
  const log = (await q(`select actor_id, previous_value, new_value from admin_audit_log where action_type='ROLE_CHANGE' and target_id=$1 order by id desc limit 1`, [target.id]))[0];
  check('The role change is logged with the developer administrator as actor', log && log.actor_id === 'DEV001' && log.previous_value === 'NONE' && log.new_value === 'NORMAL', JSON.stringify(log));
  r = await call(GH, 'PUT', `/api/admin/manage/student/role?targetId=${target.id}&newRole=NONE`, D());
  check('The developer administrator returns the student to Student', r.status === 200, `${r.status}`);

  r = await call(GH, 'POST', '/api/admin/manage/toggle-user-status', O({ body: { targetUserId: target.id, enabled: false, disableOption: 'UNTIL_CHANGED', reason: 'E2E access check' } }));
  check('The office disables the account', r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
  r = await call(GH, 'GET', '/api/student/room', as(target.reg, target.token));
  check("The disabled student's open session no longer works", r.status === 401 || r.status === 403, `${r.status}`);
  const relog = await ghLogin(target.reg, PW);
  check('The disabled student cannot sign in (no session is issued)', !(relog.json && relog.json.token) && !(relog.json && relog.json.success), `${relog.status} ${JSON.stringify(relog.json).slice(0, 120)}`);
  r = await call(GH, 'POST', '/api/admin/manage/toggle-user-status', O({ body: { targetUserId: target.id, enabled: true } }));
  check('The office enables the account again', r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
  const back = await ghLogin(target.reg, PW);
  check('The student signs in again', back.status === 200 && !!(back.json && back.json.token), `${back.status}`);
  r = await call(GH, 'POST', '/api/admin/manage/toggle-user-status', O({ body: { targetUserId: 'OFF001', enabled: false, reason: 'E2E' } }));
  check('The office cannot disable its own account', r.status >= 400 && r.status < 500, `${r.status} ${r.text.slice(0, 120)}`);

  // ── Staff accounts get staff roles only ──────────────────────────────
  r = await call(GH, 'POST', '/api/admin/manage/staffs', O({ body: { id: 'E2ERBAC2', name: 'E2E Rep', role: 'HEAD' } }));
  check('A staff account cannot be given a student role', r.status === 400, `${r.status} ${r.text.slice(0, 120)}`);
  r = await call(GH, 'POST', '/api/admin/manage/staffs', O({ body: { id: 'E2ERBAC3', name: 'E2E Office', role: 'STAFF_ADMIN' } }));
  check('Only the developer administrator gives the Office role', r.status === 403, `${r.status} ${r.text.slice(0, 120)}`);
  r = await call(GH, 'POST', '/api/admin/manage/staffs', O({ body: { id: 'E2ERBAC4', name: 'E2E Electrician', role: 'STAFF_ELECTRITION' } }));
  check('The office adds an electrician (older spelling accepted)', r.status === 200, `${r.status} ${r.text.slice(0, 120)}`);
  const elec = (await q(`select role from users where id='E2ERBAC4'`))[0];
  check('The electrician is stored as STAFF_ELECTRICIAN', elec && elec.role === 'STAFF_ELECTRICIAN', JSON.stringify(elec));
  check('No account was created for refused staff', (await q(`select 1 from users where id in ('E2ERBAC1','E2ERBAC2','E2ERBAC3')`)).length === 0);

  // ── The office promotes one department of one hostel (as GCES Office does) ─
  const eee = async () => Object.fromEntries((await q(`select u.id, s.gender, s.year from students s join users u on u.id=s.user_id where s.dept='EEE'`)).map((x) => [x.id, x]));
  const eee0 = await eee();
  const head2 = (await ghLogin(headReg, PW)).json.token; // the hand-over above ended the earlier session
  r = await call(GH, 'POST', '/api/admin/manage/students/promote-cascade', as(headReg, head2, { body: { headId, dept: 'EEE', gender: 'MALE', confirmation: 'DELETE YEAR 4', lastDay: '2026-12-10' } }));
  check('The Hostel Rep cannot promote a department (403)', r.status === 403, `${r.status} ${r.text.slice(0, 120)}`);
  r = await call(GH, 'POST', '/api/admin/manage/students/promote-cascade', O({ body: { headId: '', dept: 'EEE', gender: 'FEMALE', confirmation: 'DELETE YEAR 4', lastDay: '2026-12-10' } }));
  check('The office promotes EEE in the girls hostel only', r.status === 200, `${r.status} ${r.text.slice(0, 160)}`);
  const eee1 = await eee();
  const okMove = Object.values(eee0).length > 0 && Object.values(eee0).every((b) => {
    const a = eee1[b.id];
    return b.gender === 'FEMALE' ? (b.year === 4 ? !a : a && a.year === b.year + 1) : a && a.year === b.year;
  });
  check('Girls moved up one year; boys of EEE are unchanged', okMove, JSON.stringify({ before: eee0, after: eee1 }));
  const prom = (await q(`select actor_id from admin_audit_log where action_type='CASCADE_PROMOTE' order by id desc limit 1`))[0];
  check('The promotion is logged with the office as actor', prom && prom.actor_id === 'OFF001', JSON.stringify(prom));

  // ── Mess Reduction: only accounts with a student record sign in as students ─
  r = await call(MR, 'POST', '/api/auth/login', { body: { identifier: 'DEV001', password: 'DevAdmin@123' } });
  check('The developer staff account cannot sign in to Mess Reduction as a student', r.status >= 400 && r.status < 500, `${r.status} ${r.text.slice(0, 120)}`);

  await db.end();
  summary();
})().catch((e) => { console.error(e); process.exit(1); });
