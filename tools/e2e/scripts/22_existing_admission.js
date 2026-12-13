// "Already in the hostel" admission (fixture copy only: it adds three students).
// Students who lived in the hostel before the app was used are added without a joining
// date; their stay starts on the 1st of the current month so the month is billed in full.
const lib = require('./lib');
const { GH, call, check, summary, ghLogin, clientIp } = lib;
const db = lib.db();
const q = async (t, p) => (await db.query(t, p)).rows;
const as = (who, token, extra = {}) => ({ token, headers: { 'X-Forwarded-For': clientIp(who) }, ...extra });
const ymd = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

(async () => {
  if (!/_e2e$/.test(lib.DB)) throw new Error('22_existing_admission.js adds students; run it only on an _e2e database');
  await db.connect();
  const off = (await ghLogin('OFF001', 'Office@123')).json.token;
  const O = (extra = {}) => as('OFF001', off, extra);
  const now = new Date();
  const first = ymd(new Date(now.getFullYear(), now.getMonth(), 1));
  const stayOf = async (reg) => (await q(`select admission_category cat, joined_on::text j from student_hostel_stays where register_no=$1 and exit_processed_at is null`, [reg]))[0];

  let r = await call(GH, 'POST', '/api/admin/manage/add-single', O({ body: { id: '830124104501', dept: 'CSE', year: 4, gender: 'MALE', admissionCategory: 'EXISTING' } }));
  check('Office adds a current 4th-year student as "Already in the hostel" without a date', r.status === 200, `${r.status} ${r.text.slice(0, 200)}`);
  let st = await stayOf('830124104501');
  check(`The stay starts on the 1st of this month (${first})`, st && st.cat === 'EXISTING' && st.j === first, JSON.stringify(st));

  r = await call(GH, 'POST', '/api/admin/manage/add-bundle', O({ body: { headId: '', startRegNo: '830124104502', endRegNo: '830124104503', dept: 'CSE', year: 4, gender: 'MALE', excludeRegNos: [], admissionCategory: 'EXISTING' } }));
  check('Office adds a range as "Already in the hostel" without a date', r.status === 200, `${r.status} ${r.text.slice(0, 200)}`);
  const both = [await stayOf('830124104502'), await stayOf('830124104503')];
  check('Every student in the range starts on the 1st of this month', both.every((x) => x && x.cat === 'EXISTING' && x.j === first), JSON.stringify(both));

  await db.end();
  summary();
})().catch((e) => { console.error(e); process.exitCode = 1; });
