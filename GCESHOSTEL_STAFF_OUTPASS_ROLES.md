# Task: Add Outpass staff roles to the GCESHostel staff module

> **For:** a coding agent working in the **GCESHostel** repository (`server/` Kotlin / Spring Boot 3.5, Flyway; office/admin client).
> **Requested by:** the GCES Kaveri Hostel **Outpass** app team.

---

## 1. Background

The GCES Kaveri Hostel **Outpass** app (Node.js + Prisma) now runs inside the shared GCESHostel PostgreSQL database `hosteldb`:

| Tables | Owner | Outpass access |
| --- | --- | --- |
| `users`, `students`, `staffs` | GCESHostel | **read-only** |
| `mr_*` | MessReduction | none |
| `op_*` | Outpass | read/write |

- Students already log in to Outpass with their GCESHostel `users` account (register number + BCrypt password).
- **Next: staff.** Staff accounts and their Outpass roles will be managed **only from the GCESHostel Staff page**. The Outpass app will stop managing staff and will just log staff in using `users` + `staffs`.

**Your job:** let a GCESHostel admin set, for every staff member, **which Outpass role they have** and the **department / year** that role covers.

---

## 2. Outpass roles

| `outpass_role` value | Needs `department` | Needs `outpass_year` | What the role does in Outpass |
| --- | --- | --- | --- |
| `FACULTY_ADVISOR` | **Yes** | **Yes** (1–4) | First-level approval for students of that department + year; manages that student list |
| `WARDEN` | No | **Yes** (1–4, or `0` = all years) | Final approval, gate QR scan (out/in), hostel updates, scan logs |
| `CONTROLLER` | No | No | Parent phone-call verification |
| `ADMIN` | No | No | Full Outpass access: reports, stats, all requests |
| `NULL` (not set) | – | – | **No Outpass access** (default for every existing staff member) |

**Each staff member has at most one Outpass role** (decided by the project owner).

Typical setup: about 31 faculty advisors (CSE, ECE, EEE, MECH, CIVIL, MCT × years I–IV, sometimes 2 per class), 4 wardens (one per year), 2 controllers, 1 admin.

---

## 3. Required changes

### 3.1 Database: new Flyway migration

Use the **next free version number** after the latest existing migration (the architecture doc lists `V1..V56`, so most likely `V57`). Check `src/main/resources/db/migration` first.

`V57__Add_Outpass_Role_To_Staffs.sql`:

```sql
-- Outpass (GCES Kaveri Hostel gate-pass app) role per staff member.
-- NULL = no Outpass access. Read by the Outpass service (read-only).
ALTER TABLE staffs
    ADD COLUMN IF NOT EXISTS outpass_role VARCHAR(30),
    ADD COLUMN IF NOT EXISTS outpass_year INTEGER;

ALTER TABLE staffs
    ADD CONSTRAINT chk_staffs_outpass_role
        CHECK (outpass_role IS NULL OR outpass_role IN ('FACULTY_ADVISOR', 'WARDEN', 'CONTROLLER', 'ADMIN')),
    ADD CONSTRAINT chk_staffs_outpass_year
        CHECK (outpass_year IS NULL OR outpass_year BETWEEN 0 AND 4),
    ADD CONSTRAINT chk_staffs_outpass_scope CHECK (
        outpass_role IS NULL
        OR (outpass_role = 'FACULTY_ADVISOR' AND department IS NOT NULL AND outpass_year BETWEEN 1 AND 4)
        OR (outpass_role = 'WARDEN' AND outpass_year BETWEEN 0 AND 4)
        OR (outpass_role IN ('CONTROLLER', 'ADMIN'))
    );

CREATE INDEX IF NOT EXISTS idx_staffs_outpass_role ON staffs(outpass_role);
```

Rules:
- Both columns stay **nullable**, so existing rows are unaffected.
- Do **not** rename or remove any existing `staffs` / `users` column. The Outpass app depends on: `users.id`, `users.name`, `users.email`, `users.password`, `users.register_number`, `users.is_enabled`, `users.disabled_until`, `users.disable_reason`, `staffs.user_id`, `staffs.department`, `staffs.phone_number`, `staffs.gender`.
- `staffs` already has `updated_at` + the `set_updated_at()` trigger, so nothing extra is needed for that.
- **Cloud sync:** `staffs` is one of the 24 tables synced by `IncrementalSyncService`. Make sure the migration runs on **both** the local DB and the cloud DB (`CLOUD_DB_URL`) before the sync copies rows, and that the sync's column handling copies the new columns. If the sync uses an explicit column list for `staffs`, add the two new columns to it.

### 3.2 Backend (Kotlin)

1. **Entity:** add to the staff entity (the one mapped to `staffs`):
   ```kotlin
   @Column(name = "outpass_role", length = 30)
   @Enumerated(EnumType.STRING)
   var outpassRole: OutpassRole? = null

   @Column(name = "outpass_year")
   var outpassYear: Int? = null
   ```
   ```kotlin
   enum class OutpassRole { FACULTY_ADVISOR, WARDEN, CONTROLLER, ADMIN }
   ```
2. **DTOs:** add `outpassRole` and `outpassYear` to the staff create/update request DTOs and to the staff response DTO / list view.
3. **Validation** (in the service, mirroring the DB constraint, with clear error messages):
   - `FACULTY_ADVISOR`: `department` is required and must be a valid department code (same codes as `students.dept` / the `departments` table, e.g. `CSE`, `ECE`, `EEE`, `MECH`, `CIVIL`, `MCT`); `outpassYear` must be 1–4.
   - `WARDEN`: `outpassYear` must be 0–4 (0 = all years).
   - `CONTROLLER` / `ADMIN`: force `outpassYear = null`.
   - `null` role: force `outpassYear = null`.
4. **Permissions:** only `STAFF_ADMIN` and above (`HEAD`, `DEV_ADMIN`) may set or change `outpassRole` / `outpassYear`. Write an `admin_audit_log` entry when they change (`action_type = 'OUTPASS_ROLE_CHANGE'`, previous/new value).
5. **Cache:** if staff data is cached (Caffeine), evict it on update so the new role shows immediately.
6. **Tests:** add tests for the validation rules and the permission check.

### 3.3 Office / admin client: Staff page

On the **Add Staff** and **Edit Staff** forms, add an "Outpass Access" section:

| Field | Control | Options / behaviour |
| --- | --- | --- |
| Outpass Role | Dropdown | `None` (default), `Faculty Advisor`, `Warden`, `Controller`, `Admin` |
| Department | Existing department field | Required when role = Faculty Advisor |
| Outpass Year | Dropdown | `I Year`=1, `II Year`=2, `III Year`=3, `IV Year`=4; also `All Years`=0, offered **only for Warden**. Shown only for Faculty Advisor / Warden. |

- In the **staff list**, show an "Outpass" column, e.g. `Faculty Advisor · CSE · II Year`, `Warden · III Year`, `Controller`, or `–`.
- Add a filter by Outpass role, if the list has filters.

### 3.4 Hostel role for faculty advisors (important)

Faculty advisors are college faculty, not hostel staff. When they are added only for Outpass access, their GCESHostel `users.role` must give them **no hostel-admin powers**: use the lowest staff-level role (e.g. `NONE`, or whatever the hierarchy uses for "no hostel permissions"). Make sure GCESHostel's own login/UI handles a staff member with that role safely (e.g. shows "no access" instead of crashing). Decide and document which role value is used.

---

## 4. Do NOT

- Do not create, alter or drop any `op_*` (Outpass) or `mr_*` (MessReduction) table.
- Do not change how `users.password` is hashed (Outpass verifies it with BCrypt `$2a$/$2b$`).
- Do not make `outpass_role` / `outpass_year` NOT NULL.
- Do not reuse `users.role` for Outpass roles; keep them separate.

---

## 5. Acceptance criteria

- [ ] Migration applies cleanly on a copy of `hosteldb` (local **and** cloud). Existing staff have `outpass_role = NULL`.
- [ ] `ddl-auto=validate` passes with the updated entity.
- [ ] An admin can set/clear the Outpass role, department and year from the Staff page; the list shows it.
- [ ] Invalid combinations are rejected by both the API (clear message) and the DB constraint.
- [ ] Only `STAFF_ADMIN`+ can change Outpass roles; each change is audit-logged.
- [ ] A faculty advisor added with the minimal hostel role cannot access GCESHostel admin features.
- [ ] Incremental local↔cloud sync carries the two new columns.
- [ ] This query returns the expected staff:
  ```sql
  SELECT u.id, u.name, u.email, s.department, s.phone_number, s.outpass_role, s.outpass_year
  FROM users u JOIN staffs s ON s.user_id = u.id
  WHERE s.outpass_role IS NOT NULL AND COALESCE(u.is_enabled, true) = true;
  ```

---

## 6. Open questions (confirm with the project owner before finishing)

1. **Staff login identifier:** do GCESHostel staff log in with `users.email`, or something else (e.g. `register_number` / staff ID)? Outpass will use the same identifier. Report the answer.
2. ~~One person, multiple Outpass roles?~~ **Decided: one person = one Outpass role.** Keep the two columns on `staffs` as specified; do not create a separate roles table.
3. Which `users.role` value should Outpass-only staff (faculty advisors) get? (See 3.4.)

---

## 7. Report back to the Outpass team

When done, report:
- the migration file name/version,
- the answers to the open questions in section 6,
- the exact department codes used in `staffs.department`,
- the `users.role` value used for Outpass-only staff.
