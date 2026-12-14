const { GH, MR, OP, call, check, loadState, saveState, summary, parseSsoForm, ghLogin } = require('./lib');
const codeFrom = (loc, key) => { const m = new RegExp(`[?&]${key}=([^&]+)`).exec(loc || ''); return m && decodeURIComponent(m[1]); };
async function handoff(ghToken, ssoPath) {
  let t;
  // The ticket endpoint is rate limited per address: wait as a patient user would.
  for (let i = 0; i < 6; i++) {
    t = await call(GH, 'POST', '/api/auth/sso-ticket', { token: ghToken });
    if (t.status !== 429) break;
    const m = /retry after (\d+)s/i.exec(t.text);
    await new Promise((res) => setTimeout(res, ((m ? Number(m[1]) : 30) + 1) * 1000));
  }
  const ticket = t.json && t.json.data;
  const page = await call(GH, 'GET', `${ssoPath}?ticket=${encodeURIComponent(ticket)}`);
  return { ticket, page, form: page.status === 200 ? parseSsoForm(page.text) : null };
}
async function post(form) {
  const u = new URL(form.action);
  const base = `${u.protocol}//${u.host}`;
  return call(base, 'POST', u.pathname, { form: form.fields });
}
(async () => {
  const s = loadState(); const PW = s.PW; s.gh = s.gh || {};
  // Outpass role-picker checks (corrected expectation)
  let r = await call(OP, 'POST', '/api/auth/login', { body: { role: 'warden', username: 'FA01', password: PW } });
  const roleOf = (tok) => JSON.parse(Buffer.from(tok.split('.')[1], 'base64url')).role;
  check('Single-role FA01 picking "warden" still gets only faculty session', r.status === 200 && roleOf(r.json.token) === 'faculty', `${r.status} ${r.json && r.json.token && roleOf(r.json.token)}`);
  r = await call(OP, 'POST', '/api/auth/login', { body: { role: 'faculty', username: 'WD01', password: PW } });
  check('Multi-role WD01 cannot claim faculty (not assigned)', r.status === 403, `${r.status} ${r.text.slice(0, 200)}`);

  for (const id of ['WD01', 'OF02', 'DW01', 'FA01', 'NA01', s.student.reg]) {
    const l = await ghLogin(id, PW);
    s.gh[id] = l.json && l.json.token;
    check(`${id} signs in to GCESHostel`, !!s.gh[id], `${l.status} ${l.text.slice(0, 100)}`);
  }
  saveState(s);

  // --- MR staff SSO
  let h = await handoff(s.gh.DW01, '/api/auth/messreduction-sso');
  check('GCESHostel renders signed MR staff form (v2)', !!(h.form && h.form.fields.sig && /hostel-staff-sso/.test(h.form.action)), `${h.page.status} ${JSON.stringify(h.form && Object.keys(h.form.fields))}`);
  r = await post(h.form);
  const dwCode = codeFrom(r.location, 'code');
  check('MR accepts handoff and redirects with one-time code', r.status === 302 && /sso-callback\?type=staff/.test(r.location) && !!dwCode, `${r.status} ${r.location}`);
  r = await post(h.form);
  check('Replay of the same signed form is refused', r.status === 302 && /error=/.test(r.location || ''), `${r.status} ${r.location}`);
  r = await call(GH, 'GET', `/api/auth/messreduction-sso?ticket=${encodeURIComponent(h.ticket)}`);
  check('One-time ticket cannot be reused', r.status === 302 && /error=unauthorized/.test(r.location || ''), `${r.status} ${r.location}`);
  r = await call(MR, 'POST', '/api/auth/staff-sso-exchange', { body: { code: dwCode } });
  check('DW01 exchanges code for MR session', r.status === 200 && r.json.role === 'DeputyWarden' && r.json.staffId === 'DW01', `${r.status} ${r.text.slice(0, 200)}`);
  r = await call(MR, 'POST', '/api/auth/staff-sso-exchange', { body: { code: dwCode } });
  check('MR code is single use', r.status === 401 || r.status === 400, `${r.status} ${r.text.slice(0, 120)}`);

  h = await handoff(s.gh.OF02, '/api/auth/messreduction-sso');
  r = await post(h.form); const ofCode = codeFrom(r.location, 'code');
  r = await call(MR, 'POST', '/api/auth/staff-sso-exchange', { body: { code: ofCode } });
  check('OF02 SSO asks to choose a position (409)', r.status === 409 && /CHOOSE_POSITION/.test(r.text), `${r.status} ${r.text.slice(0, 200)}`);
  // Pick the Office position from the server's list, as the portal does; names carry no meaning.
  const officePos = ((r.json && r.json.positions) || []).find((p) => p.role === 'Office');
  check('Position choices carry role and label', !!(officePos && officePos.position && officePos.label === 'Hostel Office'), `${r.text.slice(0, 300)}`);
  r = await call(MR, 'POST', '/api/auth/staff-sso-exchange', { body: { code: ofCode, position: officePos && officePos.position } });
  check('OF02 continues with same code after choosing office', r.status === 200 && r.json.role === 'Office', `${r.status} ${r.text.slice(0, 200)}`);

  h = await handoff(s.gh.NA01, '/api/auth/messreduction-sso');
  r = h.form ? await post(h.form) : h.page;
  let naOk = /error=/.test(r.location || '');
  if (!naOk && codeFrom(r.location, 'code')) { const x = await call(MR, 'POST', '/api/auth/staff-sso-exchange', { body: { code: codeFrom(r.location, 'code') } }); naOk = x.status === 403; }
  check('NA01 SSO into MR is refused', naOk, `${r.status} ${r.location}`);

  // --- MR student SSO (v1 form)
  h = await handoff(s.gh[s.student.reg], '/api/auth/messreduction-sso');
  check('Student MR SSO form rendered', !!(h.form && /hostel-sso/.test(h.form.action)), `${h.page.status} ${h.page.text.slice(0, 100)}`);
  r = await post(h.form); const sCode = codeFrom(r.location, 'code');
  check('MR accepts student handoff', r.status === 302 && !!sCode, `${r.status} ${r.location}`);
  r = await call(MR, 'POST', '/api/auth/sso-exchange', { body: { code: sCode } });
  check('Student exchanges code for MR session', r.status === 200 && r.json.token && r.json.registerNo === s.student.reg, `${r.status} ${r.text.slice(0, 200)}`);

  // --- Outpass SSO
  h = await handoff(s.gh.WD01, '/api/auth/outpass-sso');
  check('GCESHostel renders signed Outpass form', !!(h.form && /hostel-sso/.test(h.form.action)), `${h.page.status} ${h.page.text.slice(0, 120)}`);
  r = await post(h.form); const wCode = codeFrom(r.location, 'sso_code');
  check('Outpass accepts handoff with one-time code', r.status === 302 && !!wCode, `${r.status} ${r.location}`);
  r = await call(OP, 'POST', '/api/auth/sso-exchange', { body: { code: wCode } });
  check('WD01 (warden + controller) must choose role (409)', r.status === 409 && /CHOOSE_ROLE/.test(r.text), `${r.status} ${r.text.slice(0, 200)}`);
  r = await call(OP, 'POST', '/api/auth/sso-exchange', { body: { code: wCode, role: 'controller' } });
  check('WD01 continues as controller', r.status === 200 && roleOf(r.json.token) === 'controller', `${r.status} ${r.json && r.json.token && roleOf(r.json.token)} ${r.text.slice(0, 120)}`);
  r = await call(OP, 'POST', '/api/auth/sso-exchange', { body: { code: wCode, role: 'warden' } });
  check('Outpass code is single use', r.status === 401, `${r.status} ${r.text.slice(0, 120)}`);

  h = await handoff(s.gh.FA01, '/api/auth/outpass-sso');
  r = await post(h.form);
  r = await call(OP, 'POST', '/api/auth/sso-exchange', { body: { code: codeFrom(r.location, 'sso_code') } });
  check('FA01 SSO into Outpass as faculty', r.status === 200 && roleOf(r.json.token) === 'faculty', `${r.status} ${r.text.slice(0, 120)}`);

  h = await handoff(s.gh.DW01, '/api/auth/outpass-sso');
  r = h.form ? await post(h.form) : h.page;
  let dwRefused = /error/.test(r.location || '');
  if (!dwRefused) { const x = await call(OP, 'POST', '/api/auth/sso-exchange', { body: { code: codeFrom(r.location, 'sso_code') } }); dwRefused = x.status === 403; }
  check('DW01 (no Outpass role) SSO refused', dwRefused, `${r.status} ${r.location}`);

  h = await handoff(s.gh[s.student.reg], '/api/auth/outpass-sso');
  r = await post(h.form);
  r = await call(OP, 'POST', '/api/auth/sso-exchange', { body: { code: codeFrom(r.location, 'sso_code') } });
  check('Student SSO into Outpass', r.status === 200 && roleOf(r.json.token) === 'student', `${r.status} ${r.text.slice(0, 120)}`);

  // Tampered signature
  h = await handoff(s.gh.FA01, '/api/auth/outpass-sso');
  h.form.fields.uid = 'WD01';
  r = await post(h.form);
  check('Tampered Outpass handoff (uid swapped) refused', /sso_error=/.test(r.location || ''), `${r.status} ${r.location}`);
  summary();
})().catch((e) => { console.error(e); process.exitCode = 1; });
