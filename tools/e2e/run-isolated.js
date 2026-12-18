#!/usr/bin/env node
// Isolated, repeatable end-to-end run of GCESHostel + Mess Reduction + Outpass.
//
// Every run works on its own database (name must end in "_e2e") on a PostgreSQL
// server you point it at, and starts its own copies of the three servers on
// separate ports, so it never touches hosteldb or a running stack.
//
//   node run-isolated.js fresh
//       Drops and recreates <E2E_DB> (default hosteldb_e2e), builds the schema the
//       way a new installation would (GCESHostel Flyway, Mess Reduction, Outpass
//       migrate.js), creates the first Office and developer accounts, then runs the
//       onboarding, Mess Reduction, Outpass and SSO scenarios. Dates are relative to
//       today, so it can be repeated on any day.
//
//   node run-isolated.js freeze --from <db>
//       Copies <db> into hosteldb_e2e_fixture (refuses to overwrite one that exists;
//       pass --replace to rebuild it). The fixture holds the billing history the
//       billing scenarios need (a finalized month, token history, approved requests).
//
//   node run-isolated.js fixture
//       Recreates <E2E_DB> as a copy of hosteldb_e2e_fixture, starts the servers on
//       it (pending migrations are applied, as in a deployment) and runs the
//       billing, central-settings and round-3 scenarios. Each run starts from the
//       same fixture, so results repeat. Those scenarios are written for the
//       November/December 2026 billing months held in the fixture.
//
//   node run-isolated.js serve
//       Starts the servers on <E2E_DB> as it is (no reset, no scenarios; pending
//       migrations are applied) and holds them until RUN/release exists, to go on
//       with a manual test after the servers were rebuilt.
//
// Configuration (environment): E2E_PG_HOST/PORT/USER/PASSWORD (default
// 127.0.0.1:55432 postgres/postgres), E2E_DB, JAVA_HOME (Java 21), GH_JAR, MR_JAR,
// OP_DIR, E2E_GH_PORT/E2E_MR_PORT/E2E_OP_PORT (11000/18080/15000).
'use strict';
const fs = require('fs');
const path = require('path');
const { spawn, spawnSync } = require('child_process');
const { Client } = require('pg');

const ROOT = path.resolve(__dirname, '..', '..', '..'); // folder holding the four repositories
const PG = {
  host: process.env.E2E_PG_HOST || '127.0.0.1', port: Number(process.env.E2E_PG_PORT || 55432),
  user: process.env.E2E_PG_USER || 'postgres', password: process.env.E2E_PG_PASSWORD || 'postgres'
};
const DB = process.env.E2E_DB || 'hosteldb_e2e';
const FIXTURE = 'hosteldb_e2e_fixture';
const PORTS = { gh: Number(process.env.E2E_GH_PORT || 11000), mr: Number(process.env.E2E_MR_PORT || 18080), op: Number(process.env.E2E_OP_PORT || 15000) };
const JAVA = process.env.JAVA_HOME ? path.join(process.env.JAVA_HOME, 'bin', 'java') : 'java';
const GH_JAR = process.env.GH_JAR || newest(path.join(ROOT, 'GCESHostel', 'server', 'build', 'libs'), /^server-.*\.jar$/, /plain/);
const MR_JAR = process.env.MR_JAR || newest(path.join(ROOT, 'messreduction', 'server', 'target'), /^MessReduction-.*\.jar$/, /original/);
const OP_DIR = process.env.OP_DIR || path.join(ROOT, 'GCES_Kaveri_Hostel', 'backend');
const RUN = path.join(__dirname, '.run', new Date().toISOString().replace(/[:.]/g, '-'));

// Test-only secrets: generated per run, never production values.
const rnd = () => require('crypto').randomBytes(32).toString('hex');
const SECRET = { ghJwt: rnd(), mrJwt: rnd(), opJwt: rnd(), mrSso: rnd(), opSso: rnd(), qr: rnd() };

function newest(dir, re, not) {
  if (!fs.existsSync(dir)) return null;
  const f = fs.readdirSync(dir).filter((n) => re.test(n) && !not.test(n))
    .map((n) => ({ n, t: fs.statSync(path.join(dir, n)).mtimeMs })).sort((a, b) => b.t - a.t)[0];
  return f ? path.join(dir, f.n) : null;
}
function assertTestDb(name) {
  if (!/_e2e(_fixture)?$/.test(name)) throw new Error(`Refusing to work on database "${name}": test databases must end in _e2e`);
}
async function admin(fn) {
  const c = new Client({ ...PG, database: 'postgres' });
  await c.connect();
  try { return await fn(c); } finally { await c.end(); }
}
const ident = (n) => '"' + n.replace(/"/g, '""') + '"';
async function recreate(name, template) {
  assertTestDb(name);
  await admin(async (c) => {
    await c.query('select pg_terminate_backend(pid) from pg_stat_activity where datname = $1 and pid <> pg_backend_pid()', [name]);
    await c.query(`drop database if exists ${ident(name)}`);
    await c.query(`create database ${ident(name)}${template ? ' template ' + ident(template) : ''}`);
  });
}

const procs = [];
function start(label, cmd, args, { cwd, env, ready }) {
  const log = path.join(RUN, `${label}.log`);
  const out = fs.openSync(log, 'w');
  const p = spawn(cmd, args, { cwd, env: { ...process.env, ...env }, stdio: ['ignore', out, out], windowsHide: true });
  procs.push(p);
  return new Promise((resolve, reject) => {
    const t0 = Date.now();
    const timer = setInterval(() => {
      const text = fs.readFileSync(log, 'utf8');
      if (ready.test(text)) { clearInterval(timer); resolve(p); }
      else if (p.exitCode !== null || /APPLICATION FAILED TO START|Migration .* failed/.test(text)) {
        clearInterval(timer); reject(new Error(`${label} did not start; see ${log}`));
      } else if (Date.now() - t0 > 300000) { clearInterval(timer); reject(new Error(`${label} start timed out; see ${log}`)); }
    }, 1000);
  });
}
function stop(p) {
  if (p.exitCode !== null) return Promise.resolve();
  return new Promise((r) => { p.once('exit', r); p.kill(); setTimeout(r, 15000); });
}
async function stopAll() { for (const p of procs.splice(0).reverse()) await stop(p); }

const jdbc = `jdbc:postgresql://${PG.host}:${PG.port}/${DB}`;
const GH_ENV = {
  DB_URL: jdbc, DB_USERNAME: PG.user, DB_PASSWORD: PG.password, JWT_SECRET: SECRET.ghJwt,
  TELEGRAM_BOT_TOKEN: '', TELEGRAM_CHAT_ID: '', MAIL_USERNAME: '', MAIL_PASSWORD: '', SYNC_ENABLED: 'false', CLOUD_DB_URL: '',
  MESSREDUCTION_URL: `http://localhost:${PORTS.mr}`, MESSREDUCTION_SSO_SECRET: SECRET.mrSso, MESSREDUCTION_API_URL: `http://localhost:${PORTS.mr}`,
  OUTPASS_URL: `http://localhost:${PORTS.op}`, OUTPASS_SSO_SECRET: SECRET.opSso, NODUE_PORTAL_URL: 'http://localhost:9', HOSTEL_SSO_SECRET: ''
};
const startGh = (extra = []) => start(extra.length ? 'gh-schema' : 'gh', JAVA, ['-jar', GH_JAR, `--server.port=${PORTS.gh}`, ...extra],
  { cwd: mkdir(path.join(RUN, 'gh')), env: GH_ENV, ready: /Started \w+ in/ });
const startMr = () => start('mr', JAVA, ['-jar', MR_JAR], {
  cwd: mkdir(path.join(RUN, 'mr')), ready: /Started \w+ in/,
  env: {
    PORT: String(PORTS.mr), SPRING_DATABASE_URL: jdbc, SPRING_DATABASE_USERNAME: PG.user, SPRING_DATABASE_PASSWORD: PG.password,
    HOSTEL_DATABASE_URL: '', HOSTEL_DATABASE_USERNAME: '', HOSTEL_DATABASE_PASSWORD: '',
    JWT_SECRET: SECRET.mrJwt, JWT_EXPIRATION: '86400000', MESSREDUCTION_SSO_SECRET: SECRET.mrSso, HOSTEL_API_URL: `http://localhost:${PORTS.gh}`,
    APP_FRONTEND_URL: 'http://localhost:5173', ALLOWED_ORIGINS: 'http://localhost:5173',
    STUDENT_VERIFY_ENABLED: 'false', STUDENT_VERIFY_API_URL: '', STUDENT_VERIFY_API_KEY: '',
    TELEGRAM_BOT_TOKEN: '', TELEGRAM_CHAT_ID: '', VAPID_PUBLIC_KEY: '', VAPID_PRIVATE_KEY: '', VAPID_SUBJECT: '',
    FIREBASE_PROJECT_ID: '', FIREBASE_CLIENT_EMAIL: '', FIREBASE_PRIVATE_KEY: '', FIREBASE_PRIVATE_KEY_ID: '', FIREBASE_CLIENT_ID: '', FIREBASE_CONFIG_PATH: '',
    NOTIFICATION_BATCH_ENABLED: 'false', NOTIFICATION_REMINDER_ENABLED: 'false', MR_SEED_TEST_DATA: 'false'
  }
});
// Every key of backend/.env is set, so dotenv never fills in a real value.
const startOp = () => start('op', process.execPath, ['server.js'], {
  cwd: OP_DIR, ready: /Server running on port \d+/,
  env: {
    PORT: String(PORTS.op), DATABASE_URL: `postgresql://${PG.user}:${PG.password}@${PG.host}:${PG.port}/${DB}`, SOURCE_DATABASE_URL: '',
    JWT_SECRET: SECRET.opJwt, RESEND_API_KEY: '', FIREBASE_PROJECT_ID: '', FIREBASE_CLIENT_EMAIL: '', FIREBASE_PRIVATE_KEY: '',
    FIREBASE_SERVICE_ACCOUNT_KEY: '', FIREBASE_SERVICE_ACCOUNT_PATH: '', OUTPASS_SSO_SECRET: SECRET.opSso, QR_SECRET: SECRET.qr,
    RUN_DB_MIGRATIONS: 'true', OUTPASS_STAFF_SYNC_INTERVAL_MINUTES: '0', NODE_ENV: 'production',
    HOSTEL_API_URL: `http://localhost:${PORTS.gh}`
  }
});
function mkdir(d) { fs.mkdirSync(d, { recursive: true }); return d; }

// The first accounts of a new installation: an Office administrator and a
// developer administrator (there is no API to create the first administrator).
// Departments are the reference data GCESHostel's add-student checks against.
async function bootstrap() {
  const bcrypt = require('bcryptjs');
  const c = new Client({ ...PG, database: DB });
  await c.connect();
  try {
    await c.query(`insert into departments(code,name,created_at,created_by) values
      ('CSE','Computer Science and Engineering',now(),'e2e'),('ECE','Electronics and Communication Engineering',now(),'e2e'),
      ('MECH','Mechanical Engineering',now(),'e2e'),('EEE','Electrical and Electronics Engineering',now(),'e2e'),('CIVIL','Civil Engineering',now(),'e2e')
      on conflict do nothing`);
    for (const [id, name, email, role, pw] of [
      ['OFF001', 'E2E Office Admin', 'office.e2e@test.local', 'STAFF_ADMIN', 'Office@123'],
      ['DEV001', 'E2E Developer Admin', 'dev.e2e@test.local', 'DEV_ADMIN', 'DevAdmin@123']
    ]) {
      await c.query(`insert into users(id,name,email,password,role,is_enabled,is_profile_complete,token_version,version)
        values ($1,$2,$3,$4,$5,true,true,0,0)`, [id, name, email, bcrypt.hashSync(pw, 10), role]);
      await c.query(`insert into staffs(user_id,gender,department) values ($1,'MALE',null)`, [id]);
    }
  } finally { await c.end(); }
}

function runScripts(list) {
  const env = {
    ...process.env, E2E_GH: `http://localhost:${PORTS.gh}`, E2E_MR: `http://localhost:${PORTS.mr}`, E2E_OP: `http://localhost:${PORTS.op}`,
    E2E_DB: DB, E2E_PG_HOST: PG.host, E2E_PG_PORT: String(PG.port), E2E_PG_USER: PG.user, E2E_PG_PASSWORD: PG.password,
    E2E_STATE: path.join(RUN, 'state.json'), E2E_MR_SSO_SECRET: SECRET.mrSso, E2E_OP_SSO_SECRET: SECRET.opSso, OP_DIR, E2E_EVIDENCE: mkdir(path.join(RUN, 'evidence'))
  };
  const rows = [];
  for (const s of list) {
    console.log(`\n=== ${s} ===`);
    const r = spawnSync(process.execPath, [path.join(__dirname, 'scripts', s)], { env, encoding: 'utf8', maxBuffer: 64 << 20 });
    const out = (r.stdout || '') + (r.stderr || '');
    fs.writeFileSync(path.join(RUN, s.replace(/\.js$/, '.log')), out);
    process.stdout.write(out);
    const m = /(\d+)\/(\d+) checks passed/.exec(out);
    rows.push({ script: s, passed: m ? Number(m[1]) : 0, total: m ? Number(m[2]) : 0, exit: r.status });
  }
  return rows;
}

// ShedLock's table is not in Flyway (the live database has it; see V48). Without it every
// @SchedulerLock job (food snapshot, midnight reset, away marking) fails in the test database.
async function ensureShedlock() {
  assertTestDb(DB);
  const c = new Client({ ...PG, database: DB }); await c.connect();
  try {
    await c.query(`CREATE TABLE IF NOT EXISTS shedlock (name VARCHAR(64) NOT NULL PRIMARY KEY,
      lock_until TIMESTAMP NOT NULL, locked_at TIMESTAMP NOT NULL, locked_by VARCHAR(255) NOT NULL)`);
  } finally { await c.end(); }
}

async function main() {
  const [mode, ...rest] = process.argv.slice(2);
  assertTestDb(DB);
  mkdir(RUN);
  if (mode === 'freeze') {
    const from = rest[rest.indexOf('--from') + 1];
    if (!rest.includes('--from') || !from) throw new Error('usage: run-isolated.js freeze --from <database>');
    const exists = await admin(async (c) => (await c.query('select 1 from pg_database where datname=$1', [FIXTURE])).rowCount > 0);
    if (exists && !rest.includes('--replace')) throw new Error(`${FIXTURE} exists; pass --replace to rebuild it`);
    // CREATE DATABASE ... TEMPLATE needs the source to be idle: stop the servers using it first.
    const busy = await admin(async (c) => (await c.query('select count(*)::int n from pg_stat_activity where datname=$1', [from])).rows[0].n);
    if (busy) throw new Error(`${from} has ${busy} open connection(s); stop the applications using it first`);
    await recreate(FIXTURE, from);
    console.log(`${FIXTURE} is now a copy of ${from}`);
    return;
  }
  if (!GH_JAR || !MR_JAR) throw new Error('Build the servers first (GCESHostel :server:bootJar, messreduction mvn package) or set GH_JAR / MR_JAR');
  console.log(`run folder ${RUN}\nGH ${GH_JAR}\nMR ${MR_JAR}\ndatabase ${DB} on ${PG.host}:${PG.port}`);
  let scripts;
  if (mode === 'fresh') {
    await recreate(DB);
    await ensureShedlock();
    // GCESHostel's oldest tables predate its Flyway history (V48 onwards), so a new
    // database gets them from the entities once, then Flyway applies every migration.
    const p = await startGh(['--spring.flyway.enabled=false', '--spring.jpa.hibernate.ddl-auto=update']);
    await stop(p); procs.splice(procs.indexOf(p), 1);
    await startGh();
    await bootstrap();
    scripts = ['01_setup.js', '01b_onboard_rest.js', '02_mr.js', '03_mr_flow.js', '04_outpass.js', '05_sso.js', '14_outpass_guards.js', '15_mr_guards.js'];
  } else if (mode === 'fixture') {
    const has = await admin(async (c) => (await c.query('select 1 from pg_database where datname=$1', [FIXTURE])).rowCount > 0);
    if (!has) throw new Error(`${FIXTURE} does not exist; create it with: node run-isolated.js freeze --from <database>`);
    await recreate(DB, FIXTURE);
    await ensureShedlock();
    await startGh();
    scripts = ['00_contacts.js', '16_lifecycle_billing.js', '17_central_settings.js', '18_round3.js', '18b_review_fixes.js', '19_promotion.js', '20_mr_app_halts.js', '21_rbac.js', '22_existing_admission.js', '23_new_rules.js', '24_mr_away.js'];
  } else if (mode === 'serve') {
    assertTestDb(DB);
    await startGh();
    scripts = [];
    if (!rest.includes('--hold')) rest.push('--hold');
  } else {
    throw new Error('usage: run-isolated.js fresh | fixture | serve | freeze --from <database>');
  }
  await startMr();
  await startOp();
  const only = rest.find((a) => a.startsWith('--only='));
  if (only) scripts = scripts.filter((s) => only.slice(7).split(',').some((x) => s.startsWith(x)));
  const rows = runScripts(scripts);
  // --hold keeps the stack up after the scripts (for a device walk-through) until RUN/release exists.
  if (rest.includes('--hold')) {
    console.log(`holding: GH ${PORTS.gh}, MR ${PORTS.mr}, OP ${PORTS.op}; create ${path.join(RUN, 'release')} to stop`);
    while (!fs.existsSync(path.join(RUN, 'release'))) await new Promise((r) => setTimeout(r, 2000));
  }
  console.log('\n=== summary ===');
  for (const r of rows) console.log(`${r.exit === 0 ? 'PASS' : 'FAIL'}  ${r.script.padEnd(26)} ${r.passed}/${r.total}`);
  const migrations = await (async () => {
    const c = new Client({ ...PG, database: DB }); await c.connect();
    try {
      const fw = (await c.query('select version, success from flyway_schema_history where version is not null order by installed_rank')).rows;
      const op = (await c.query('select * from op_schema_migrations order by 1')).rows;
      return { flyway: fw.map((r) => `${r.version}${r.success ? '' : ' FAILED'}`), outpass: op.map((r) => Object.values(r)[0]) };
    } finally { await c.end(); }
  })();
  console.log('GCESHostel Flyway:', migrations.flyway.join(' '));
  console.log('Outpass migrations:', migrations.outpass.join(' '));
  fs.writeFileSync(path.join(RUN, 'summary.json'), JSON.stringify({ mode, database: DB, rows, migrations }, null, 2));
  process.exitCode = rows.every((r) => r.exit === 0) ? 0 : 1;
}

main().catch((e) => { console.error(e.message || e); process.exitCode = 1; })
  .finally(async () => { await stopAll(); if (!['freeze'].includes(process.argv[2])) console.log(`logs in ${RUN}`); });
process.on('SIGINT', async () => { await stopAll(); process.exit(130); });
