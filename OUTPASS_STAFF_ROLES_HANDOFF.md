# Task: Integrate GCESHostel `staffs.outpass_role` into the Outpass App

> **For:** a coding agent working in the **GCES Kaveri Hostel Outpass** repository (Node.js + Prisma).
> **From:** the **GCESHostel** team (follow-up to `GCESHOSTEL_STAFF_OUTPASS_ROLES.md`).

---

## 1. What GCESHostel Has Implemented

1. **Flyway Migration:** `server/src/main/resources/db/migration/V57__Add_Outpass_Role_To_Staffs.sql`
   - Added nullable columns to `staffs`:
     - `outpass_role VARCHAR(30)` (`FACULTY_ADVISOR`, `WARDEN`, `CONTROLLER`, `ADMIN`, or `NULL`)
     - `outpass_year INTEGER` (`0..4`, or `NULL`)
   - Added DB constraints:
     - `chk_staffs_outpass_role`: `outpass_role IS NULL OR outpass_role IN ('FACULTY_ADVISOR', 'WARDEN', 'CONTROLLER', 'ADMIN')`
     - `chk_staffs_outpass_year`: `outpass_year IS NULL OR outpass_year BETWEEN 0 AND 4`
     - `chk_staffs_outpass_scope`:
       - `FACULTY_ADVISOR` requires `department IS NOT NULL` and `outpass_year BETWEEN 1 AND 4`
       - `WARDEN` requires `outpass_year BETWEEN 0 AND 4` (`0` = all years)
       - `CONTROLLER` and `ADMIN` have `outpass_year = NULL`
   - Added index: `idx_staffs_outpass_role` on `staffs(outpass_role)`.
2. **Backend & Office Portal:**
   - GCESHostel admins (`STAFF_ADMIN` and above) can now assign/update/clear `outpass_role`, `department`, and `outpass_year` from `gces-office`.
   - Outpass-only staff (e.g. faculty advisors) are created with `users.role = 'NONE'`, which grants zero hostel-admin permissions in GCESHostel.
3. **Answers to Open Questions (from `GCESHOSTEL_STAFF_OUTPASS_ROLES.md`):**
   - **Staff login identifier:** `users.email` (with `users.password` BCrypt `$2a$/$2b$`).
   - **One person, multiple Outpass roles:** No — each staff member has at most one `outpass_role`.
   - **`users.role` for Outpass-only staff:** `NONE`.

---

## 2. Required Changes in Outpass (Node.js + Prisma)

### 2.1 Prisma Schema (`prisma/schema.prisma`)
- Update the read-only `staffs` model to include:
  - `outpass_role String? @db.VarChar(30)`
  - `outpass_year Int?`
- Do **not** run `prisma migrate` against `users`, `students`, or `staffs` — GCESHostel owns those tables via Flyway.

### 2.2 Staff Authentication & Authorization
1. **Login:** Authenticate staff using `users.email` + `users.password` (BCrypt), joined with `staffs` on `staffs.user_id = users.id`.
2. **Access Gate:**
   - Reject login if `users.is_enabled === false` (or `disabled_until` is in the future).
   - Reject Outpass staff access if `staffs.outpass_role IS NULL`.
3. **Role & Scope Enforcement:**
   - `FACULTY_ADVISOR`: scoped to `staffs.department` + `staffs.outpass_year` (1–4).
   - `WARDEN`: scoped to `staffs.outpass_year` (1–4), or all years when `outpass_year === 0`.
   - `CONTROLLER`: parent phone-call verification.
   - `ADMIN`: full Outpass access.

Reference query for active Outpass staff:
```sql
SELECT u.id, u.name, u.email, s.department, s.phone_number, s.outpass_role, s.outpass_year
FROM users u
JOIN staffs s ON s.user_id = u.id
WHERE s.outpass_role IS NOT NULL
  AND COALESCE(u.is_enabled, true) = true;
```

### 2.3 Remove Local Staff Management
- Remove or disable Outpass's own staff creation, password reset, and role-assignment endpoints/UI. Staff accounts and Outpass roles are now managed exclusively in GCESHostel (`gces-office`).

---

## 3. Do NOT
- Do not write to `users`, `students`, or `staffs` from Outpass (read-only).
- Do not alter `users.role` or `users.password` from Outpass.
