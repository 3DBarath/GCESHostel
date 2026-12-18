// Small helpers for the end-to-end run against the local hosteldb stack.
const fs = require('fs');
const path = require('path');

// Overridable so the same scripts run against an isolated stack (see run-isolated.sh).
const GH = process.env.E2E_GH || 'http://localhost:10000';
const MR = process.env.E2E_MR || 'http://localhost:8080';
const OP = process.env.E2E_OP || 'http://localhost:5000';
const DB = process.env.E2E_DB || 'hosteldb';
const STATE = process.env.E2E_STATE || path.join(__dirname, '..', '.run', 'state.json');
// Evidence (JSON views, exports) goes here; the runner points it at the run folder.
const EVIDENCE = process.env.E2E_EVIDENCE || path.join(__dirname, '..', '.run', 'evidence');

/** A pg client for reading the database under test (scripts only read; workflows go through the APIs). */
function db() {
  const { Client } = require('pg');
  return new Client({ host: process.env.E2E_PG_HOST || '127.0.0.1', port: Number(process.env.E2E_PG_PORT || 55432),
    user: process.env.E2E_PG_USER || 'postgres', password: process.env.E2E_PG_PASSWORD || 'postgres', database: DB });
}

const results = [];

async function call(base, method, p, { token, body, form, headers = {} } = {}) {
  const h = { ...headers };
  let payload;
  if (token) h.Authorization = `Bearer ${token}`;
  if (form) {
    h['Content-Type'] = 'application/x-www-form-urlencoded';
    payload = new URLSearchParams(form).toString();
  } else if (body !== undefined) {
    h['Content-Type'] = 'application/json';
    payload = JSON.stringify(body);
  }
  const res = await fetch(base + p, { method, headers: h, body: payload, redirect: 'manual' });
  const text = await res.text();
  let json = null;
  try { json = JSON.parse(text); } catch { /* not JSON */ }
  return { status: res.status, json, text, location: res.headers.get('location'), headers: Object.fromEntries(res.headers) };
}

function check(name, ok, detail = '') {
  results.push({ name, ok: !!ok, detail });
  console.log(`${ok ? 'PASS' : 'FAIL'}  ${name}${detail ? '  -- ' + detail : ''}`);
  return !!ok;
}

function loadState() {
  return fs.existsSync(STATE) ? JSON.parse(fs.readFileSync(STATE, 'utf8')) : {};
}
function saveState(s) {
  fs.mkdirSync(path.dirname(STATE), { recursive: true });
  fs.writeFileSync(STATE, JSON.stringify(s, null, 2));
}

function summary() {
  const failed = results.filter((r) => !r.ok);
  console.log(`\n${results.length - failed.length}/${results.length} checks passed`);
  if (failed.length) process.exitCode = 1;
}

/** Parses the auto-submit SSO form GCESHostel returns: { action, fields }. */
function parseSsoForm(html) {
  const action = (html.match(/<form[^>]*action="([^"]+)"/i) || [])[1];
  const fields = {};
  for (const m of html.matchAll(/<input[^>]*name="([^"]+)"[^>]*value="([^"]*)"/gi)) fields[m[1]] = m[2];
  return { action: action && action.replace(/&amp;/g, '&'), fields };
}

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

/** GCESHostel login; waits out the login rate limit (429 + Retry-After) like a patient user. */
// Each simulated person logs in from their own device/IP (loopback is a trusted proxy).
function clientIp(id) { let h = 0; for (const c of String(id)) h = (h * 31 + c.charCodeAt(0)) >>> 0; return `10.${(h >> 16) & 255}.${(h >> 8) & 255}.${(h & 255) || 1}`; }
async function ghLogin(identifier, password) {
  for (let i = 0; i < 5; i++) {
    const r = await call(GH, 'POST', '/api/login', { body: { identifier, password, deviceId: 'e2e-' + identifier }, headers: { 'X-Forwarded-For': clientIp(identifier) } });
    if (r.status !== 429) return r;
    const m = /retry after (\d+)s/i.exec(r.text);
    const wait = (m ? Number(m[1]) : 60) + 2;
    console.log(`      (GCESHostel login rate limit: waiting ${wait}s)`);
    await sleep(wait * 1000);
  }
  throw new Error('GCESHostel login still rate limited');
}

/** The office records the in-person check (visit, dues, receipt) that final approval now requires. */
function mrOfficeVerify(token, formId, receiptNumber = 'E2E-R-' + formId) {
  return call(MR, 'PUT', `/api/hostelStaff/staff/office/${formId}/verification`, { token,
    body: { visitedInPerson: true, duesCleared: true, receiptVerified: true, receiptNumber, note: 'Checked at the counter (E2E)' } });
}

/**
 * The student records their room in the GCES Hostel app, as the app asks them to. Mess Reduction
 * takes the room from these records. If room collection is not open for the student's hostel,
 * the office opens it first (as it does at the start of an academic year).
 */
async function recordStudentRoom(reg, password, roomNumber) {
  const login = await ghLogin(reg, password);
  const token = login.json && login.json.token;
  if (!token) return login;
  const headers = { 'X-Forwarded-For': clientIp(reg) };
  let r = await call(GH, 'GET', '/api/student/room', { token, headers });
  const st = r.json && r.json.data;
  if (st && st.state === 'NO_PERIOD') {
    const office = await ghLogin('OFF001', 'Office@123');
    r = await call(GH, 'POST', '/api/office/rooms/periods', { token: office.json && office.json.token, headers: { 'X-Forwarded-For': clientIp('OFF001') },
      body: { hostel: st.hostel, label: 'E2E academic year', notifyStudents: false } });
    if (r.status !== 200) return r;
  }
  return call(GH, 'PUT', '/api/student/room', { token, headers, body: { roomNumber } });
}

// A valid, made-up 10-digit mobile number for a test account (the same id always gets the same number).
function testPhone(id) { let h = 7; for (const ch of String(id)) h = (h * 131 + ch.charCodeAt(0)) % 1000000000; return '9' + String(h).padStart(9, '0'); }

// The days a Mess Reduction request reduces, worked out independently of the servers.
// f: { l: leave date, t: "to" date or null, a: arrival date, n: stored days, k: stored deduction or null }
// (dates as YYYY-MM-DD). The leaving and arrival days are billed; of the days in between
// (up to the "to" date when earlier), the deduction is not reduced and the rest are,
// starting the day after leaving. Requests without a stored deduction stored their days
// as (leave to "to"/arrival, both included) - deduction, so it is worked out from those.
function mrDeduction(f) {
  const count = (from, to) => Math.round((Date.parse(to) - Date.parse(from)) / 86400000) + 1;
  return f.k !== null && f.k !== undefined ? Number(f.k) : Math.max(0, count(f.l, f.t || f.a) - Number(f.n));
}
function mrReducedDates(f) {
  const day = (s, n) => { const d = new Date(s + 'T00:00:00Z'); d.setUTCDate(d.getUTCDate() + n); return d.toISOString().slice(0, 10); };
  let lastAway = day(f.a, -1);
  if (f.t && f.t < lastAway) lastAway = f.t;
  const between = [];
  for (let d = day(f.l, 1); d <= lastAway; d = day(d, 1)) between.push(d);
  return between.slice(0, Math.max(0, between.length - mrDeduction(f)));
}

module.exports = { mrReducedDates, mrDeduction, testPhone, recordStudentRoom, mrOfficeVerify, clientIp, GH, MR, OP, DB, EVIDENCE, db, call, check, loadState, saveState, summary, parseSsoForm, sleep, ghLogin };
