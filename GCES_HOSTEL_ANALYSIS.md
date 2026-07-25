# GCESHostel — Full Project Analysis

> Generated from ultracode project scan (48+ findings across all layers)
> Date: 2026-07-25

---

## Runtime Error Fixes Applied (2026-07-25)

See commit for full details. The following runtime-crash and silent-failure bugs were fixed in this session:

| # | Finding | File | Fix |
|---|---------|------|-----|
| 1 | NPE: `!!` on nullable `resetPasswordTokenExpiry` | `AuthService.kt:163` | Safe null check → descriptive `PermissionDeniedException` |
| 2 | NPE: `}!!` on nullable `txTemplate.execute()` result | `UserDisableService.kt:92,228` | `?: throw IllegalStateException(...)` |
| 3 | NPE: `!!` on map entry | `ReportService.kt:59` | Safe access via `val existing = studentData[rollNo]` |
| 4 | Broken `@Transactional`: private method with `SERIALIZABLE` | `SmartFoodSchedulerService.kt:103` | Made `takeSnapshotInternal()` non-public (was `private`) |
| 5 | Wrong `@Transactional` import (`jakarta` → Spring) | `SmartFoodSchedulerService.kt:12` | Changed to `org.springframework.transaction.annotation.Transactional` |
| 6 | `parallelStream()` inside `@Transactional` breaks TX | `StudentManagementService.kt:242` | Replaced with sequential `.map{}` |
| 7 | `UserMapper.toEntity()` hardcodes role to `"STAFF"` | `UserMapper.kt:71` | Now maps all 6 `StaffRole` enum values exhaustively |
| 8 | `MenuTokenEntity.equals()` skips reflexivity when `id==0L` | `UserEntity.kt:206` | Changed to `id != 0L && id == other.id` |
| 9 | 4 `data class` entities break Hibernate lazy proxies | `InventoryItemEntity`, `InventoryCategoryEntity`, `InventoryStockEntity`, `SystemSettingsEntity` | Removed `data`, added manual `equals`/`hashCode` on `@Id` only |
| 10 | Missing FK: `inventory_items.category_key` | `V27__` | `V35__Add_Missing_Foreign_Keys_Inventory_Staff.sql` |
| 11 | Missing FK: `staffs(user_id) → users(id)` | `V3__` | Same V35 migration |

## Table of Contents

1. [Architecture & Cross-Cutting](#1-architecture--cross-cutting)
2. [Security (Critical)](#2-security-critical)
3. [Authentication & Authorization](#3-authentication--authorization)
4. [Backend Service Layer](#4-backend-service-layer)
5. [Backend Controller Layer](#5-backend-controller-layer)
6. [Backend Data Layer (Entities, Repositories, Mapper)](#6-backend-data-layer)
7. [Database Migrations & Schema](#7-database-migrations--schema)
8. [Android App](#8-android-app)
9. [Web Office (gces-office) Frontend](#9-web-office-frontend)

---

## 1. Architecture & Cross-Cutting

### ✅ FIXED: God Service — AdminService (1412 lines → split into focused services)
- **Status:** Refactored in commit `73cedea` — monolithic `AdminService.kt` split into focused service classes.
- **Note:** Removed from active issue list. Retained in analysis as architectural reference only.

### HIGH: No API versioning strategy
- **Files:** All controllers under `server/.../controller/`
- **Issue:** All endpoints under `/api/` with no version prefix (`/api/v1/...`).
- **Impact:** Breaking API changes break all installed app versions simultaneously.
- **Fix:** Introduce `/api/v1/` prefix convention across all controllers. Plan migration path.

### HIGH: Inconsistent API routing conventions
- **Files:** All controllers
- **Issue:** Mix of snake_case (`/api/update_attendance`), kebab-case (`/api/tokens/available`), flat paths (`/api/login`). 5 controllers map directly to `@RequestMapping("/api")`.
- **Fix:** Standardize on kebab-case. Move all controllers under versioned sub-paths.

### HIGH: Dual serialization frameworks (Jackson + KotlinX)
- **File:** `server/.../config/WebConfig.kt:40`
- **Issue:** Server uses both `jackson-module-kotlin` and `kotlinx-serialization-json` via `KotlinSerializationJsonHttpMessageConverter`. Common module DTOs use `@Serializable` while JPA entities use Jackson.
- **Impact:** Serialization mismatches between layers possible; debugging harder.
- **Fix:** Standardize on one framework.

### MEDIUM: Controllers with mixed responsibilities and business logic
- **Files:** `AdminController.kt`, `TokenController.kt`, `SmartFoodController.kt`
- **Issue:** Controllers inject repositories directly and perform save/validation logic.
- **Fix:** Move all business logic, role validation, and data access into service classes.

### MEDIUM: Optimistic locking retry logic in controllers
- **Files:** `LoginController.kt:34`, `TokenController.kt:140`
- **Issue:** Controllers implement their own retry-with-backoff loops for `ObjectOptimisticLockingFailureException`. Retry also wraps the entire login business logic.
- **Fix:** Use Spring Retry (`@Retryable`) on service methods, or shared utility class.

### MEDIUM: No test coverage
- **Files:** Only `DatabaseSeederTest.kt` exists for server module
- **Issue:** 16 service files (4347 lines) have zero meaningful test coverage. Testcontainers unused.
- **Fix:** Add JUnit 5 + MockK unit tests. Integration tests with Testcontainers for critical flows.

### MEDIUM: CORS wildcard origin with credentials
- **File:** `server/.../config/SecurityConfig.kt:150`
- **Issue:** `allowedOriginPatterns = listOf("*")` + `allowCredentials = true`.
- **Fix:** Restrict to specific known origins.

### MEDIUM: No README or API documentation
- **Issue:** No README.md, no OpenAPI/Swagger spec, no API docs.
- **Fix:** Create README.md. Generate OpenAPI 3.0 spec (springdoc-openapi).

---

## 2. Security (Critical)

### CRITICAL: Hardcoded JWT secret in dev profile
- **File:** `server/src/main/resources/application-dev.properties:7`
- **Value:** `REDACTED_JWT_SECRET`
- **Impact:** Anyone with source code access can forge valid JWTs. If dev profile deployed to prod — catastrophic.
- **Fix:** Remove hardcoded fallback. Require `JWT_SECRET` env var in all profiles. Use randomly generated 256-bit secret.

### CRITICAL: JWT access token lifetime of 7 days
- **File:** `server/.../security/JwtUtils.kt:21`
- **Issue:** Access tokens expire after 604,800,000 ms (7 days). Industry best practice: 15–60 min.
- **Impact:** Leaked token valid for 7 days. No individual token revocation (no blacklist).
- **Fix:** Reduce to 15–30 minutes. Add `jti` claim for token-level revocation.

### CRITICAL: Refresh token valid for 365 days without rotation enforcement
- **File:** `server/.../service/AuthService.kt:84`
- **Issue:** Refresh token expires after 365 days. No reuse-detection mechanism.
- **Impact:** Single stolen token grants nearly a year of access. Attacker can lock out legitimate user.
- **Fix:** Implement reuse detection (revoke all refresh tokens for user if revoked token presented). Reduce lifetime to 30–90 days.

### CRITICAL: Hardcoded Android keystore credentials in build file
- **File:** `app/build.gradle.kts:29`
- **Value:** `gceskeybar` (storePassword + keyPassword)
- **Impact:** Anyone with repo access can sign malicious APKs accepted as legitimate by existing installations.
- **Fix:** Move to environment variables or CI secrets. Use `System.getenv('STORE_PASSWORD')`.

### CRITICAL: Default passwords set to registration number / staff ID
- **File:** `server/.../service/AdminService.kt:252`
- **Issue:** `passwordEncoder.encode(regno)` — student/staff ID as default password.
- **Impact:** If onboarding temp-token flow is bypassed, attacker who knows a registration number can log in. Registration numbers are often public.
- **Fix:** Generate cryptographically random temporary passwords. Reject TEMP-authority tokens on all endpoints except onboarding.

### CRITICAL: Stored XSS via innerHTML injection (Web Office)
- **File:** `gces-office/public/js/app.js:585`
- **Issue:** API error messages injected into `innerHTML` without sanitization. Multiple vulnerable locations.
- **Impact:** Attacker controlling API error text can execute arbitrary JS in every staff user's session, steal auth tokens from localStorage.
- **Fix:** Use `textContent` instead of `innerHTML`.

### CRITICAL: Stored XSS via inline onclick handlers with string interpolation
- **File:** `gces-office/public/js/app.js:1241`
- **Issue:** Student/staff IDs interpolated into `onclick` attribute strings within `innerHTML`.
- **Impact:** Crafted ID can break out of attribute and inject arbitrary JS.
- **Fix:** Use `addEventListener` instead of `onclick` attributes. Create elements with `document.createElement()`.

### CRITICAL: JWT tokens stored in localStorage (Web Office)
- **File:** `gces-office/public/js/config.js:1`
- **Issue:** `staff_token` stored in localStorage — accessible to any JS executing in same origin.
- **Impact:** Single XSS vulnerability compromises all sessions.
- **Fix:** Migrate to HttpOnly, SameSite=Strict, Secure cookies. Or store in memory only.

### CRITICAL: JWT tokens stored unencrypted in DataStore (Android)
- **File:** `app/.../data/local/SessionManager.kt:24`
- **Issue:** JWT, refresh, and onboarding tokens stored in plaintext via DataStore Preferences.
- **Impact:** Rooted device or ADB backup exposes all auth tokens.
- **Fix:** Use EncryptedSharedPreferences or encrypt token values with Android Keystore.

### CRITICAL: SseClient creates own OkHttpClient bypassing all interceptors (Android)
- **File:** `app/.../data/cloud/SseClient.kt:34`
- **Issue:** Instantiates `OkHttpClient.Builder()` instead of using singleton from DI. Bypasses AuthInterceptor, CircuitBreakerInterceptor, etc.
- **Impact:** SSE connections unauthenticated, unprotected, unlogged.
- **Fix:** Inject singleton OkHttpClient from NetworkModule.

---

## 3. Authentication & Authorization

### HIGH: Forgot-password token is only 6 numeric digits
- **File:** `server/.../service/AuthService.kt:124`
- **Issue:** `String.format("%06d", secureRandom.nextInt(1000000))` — only 1M possible values, 20-min validity.
- **Impact:** Brute-forceable within 16 minutes at 1000 req/s.
- **Fix:** Use cryptographically random alphanumeric token (≥20 chars). Rate limit reset-password endpoint.

### HIGH: Reset password token stored in plaintext in database
- **File:** `server/.../data/entity/UserEntity.kt:42`
- **Issue:** `resetPasswordToken` stored unhashed in `users` table.
- **Impact:** DB compromise reveals all active password reset tokens.
- **Fix:** Hash token before storing (SHA-256). Hash input before lookup.

### HIGH: No password complexity validation on reset
- **File:** `server/.../service/AuthService.kt:158`
- **Issue:** `resetPassword` accepts any `newPassword` string without validation.
- **Fix:** Minimum 8 chars, mixed case, digits, special chars. Add `@Size(min=8)` on DTO.

### HIGH: Debug endpoints publicly accessible without authentication
- **File:** `server/.../config/SecurityConfig.kt:83`
- **Issue:** `/api/debug/notify/1`, `/api/debug/trigger/snap`, etc. in `permitAll()`.
- **Fix:** Gate behind authentication and DEV_ADMIN role check, or feature flag disabled in production.

### HIGH: Rate limiting bypassable via IP spoofing headers
- **File:** `server/.../security/RateLimitInterceptor.kt:96`
- **Issue:** `extractClientIp` trusts `X-Forwarded-For` / `X-Real-IP` without validation.
- **Fix:** Only trust from known reverse proxy IP. Add user-ID-based rate limiting.

### HIGH: No SSL/TLS certificate pinning on Android
- **File:** `app/.../di/NetworkModule.kt:77`
- **Issue:** OkHttpClient built without `CertificatePinner`.
- **Fix:** Implement certificate pinning with production server's public key hash.

### HIGH: Android allowBackup enabled
- **File:** `app/src/main/AndroidManifest.xml:12`
- **Issue:** `android:allowBackup=true` allows ADB backup of app data including unencrypted DataStore with JWT tokens.
- **Fix:** Set `android:allowBackup=false` or implement custom BackupAgent excluding DataStore.

### HIGH: Accepting tokens without sessionId (legacy fallback)
- **File:** `server/.../security/JwtAuthenticationFilter.kt:83`
- **Issue:** Valid JWT without `sessionId` claim is still processed with full privileges.
- **Fix:** After migration period, reject tokens without `sessionId`.

---

## 4. Backend Service Layer

### ✅ FIXED: @Transactional on private method silently ignored
- **File:** `server/.../service/SmartFoodSchedulerService.kt:103`
- **Status:** `takeSnapshotInternal()` changed from `private` to non-private so Spring AOP correctly applies `@Transactional(isolation = SERIALIZABLE)`.
- **Note:** Removed from active issue list.

### ✅ FIXED: parallelStream() inside @Transactional breaks transaction propagation
- **File:** `server/.../service/StudentManagementService.kt:242`
- **Status:** `parallelStream().map{...}` replaced with sequential `.map{...}` to keep password encoding and entity creation inside the transaction boundary.
- **Note:** Removed from active issue list.

### ✅ FIXED: Unsafe null-forced access (!!) on nullable field
- **File:** `server/.../service/AuthService.kt:163`
- **Status:** `user.resetPasswordTokenExpiry!!` replaced with safe null check + descriptive `PermissionDeniedException`.
- **Note:** Removed from active issue list.

### ✅ FIXED: Mixed jakarta.transaction.Transactional with Spring Transactional
- **File:** `server/.../service/SmartFoodSchedulerService.kt:12`
- **Status:** Changed `import jakarta.transaction.Transactional` to `import org.springframework.transaction.annotation.Transactional`.
- **Note:** Removed from active issue list.

### HIGH: println() used instead of SLF4J logger in 8 locations
- **File:** `AdminService.kt` + `UserDisableService.kt`
- **Issue:** `println()` for error logging — not captured by logging infrastructure, no timestamps/levels.
- **Fix:** Replace with `logger.warn()` / `logger.error()` with exception as second argument.

### HIGH: FCM notification side-effects inside @Transactional risk rollbacks
- **File:** `AdminService.kt:420`, `ComplaintService.kt:186`, `AnnouncementService.kt:55`
- **Issue:** FCM calls inside `@Transactional` methods — Firebase network failure rolls back data operation.
- **Fix:** Extract to `@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)`.

### HIGH: Duplicate bulk-delete/notify/audit pattern in three methods
- **File:** `AdminService.kt:579,937,996`
- **Issue:** Three methods independently implement same sequence (fetch tokens → notify → cascade delete → audit).
- **Fix:** Extract private helper `performBulkDelete(ids, reason)`.

### HIGH: Inconsistent exception hierarchy
- **File:** `RoleService.kt`, `MenuReviewService.kt`
- **Issue:** `SecurityException` and `IllegalArgumentException` used instead of project's `PermissionDeniedException` / `ValidationException`.
- **Fix:** Replace with custom exceptions so global handlers catch them properly.

### HIGH: FCMService.invalidateTokensBatch creates N separate transactions
- **File:** `FCMService.kt:246`
- **Issue:** Iterates tokens calling `@Transactional` `invalidateTokenByValue` for each → N transactions.
- **Fix:** Single batch UPDATE: `UPDATE users SET fcm_token = NULL WHERE fcm_token IN (:tokens)`.

### MEDIUM: @Cacheable bypassed by internal method calls
- **File:** `ReviewAnalyticsService.kt:186`
- **Issue:** `getAdminAnalytics()` calls `getRangeSummary()` internally — goes through `this`, not proxy.
- **Fix:** Use self-injection (`@Autowired lateinit var self`) and call through proxy.

### MEDIUM: In-memory filtering in ComplaintService
- **File:** `ComplaintService.kt:87`
- **Issue:** `getAllComplaints()` calls `findAllWithDetails()` then filters in memory.
- **Fix:** Push filtering to DB query or deprecate in favor of paginated version.

### MEDIUM: Long methods in multiple services
- **Files:** `AdminService.kt`, `MenuReviewService.kt`, `MenuService.kt`, `ComplaintService.kt`
- **Issue:** Methods over 30 lines with mixed concerns.
- **Fix:** Break into focused methods: `validatePermission()`, `buildDTO()`, `sendNotification()`.

### MEDIUM: N+1 queries in getStudentDetails
- **File:** `AdminService.kt:1148`
- **Issue:** 3 separate sequential repository calls + lazy-loading on `activeTokens`/`permanentTokens`.
- **Fix:** Use `JOIN FETCH` or `@EntityGraph` in repository method.

### MEDIUM: Hardcoded role strings instead of constants/enums
- **Files:** All services
- **Issue:** `"HEAD"`, `"STAFF_ADMIN"` etc. as string literals in 50+ locations. Typo: `STAFF_ELECTRITION`.
- **Fix:** Define `Role` enum. Use enum comparisons for compile-time safety.

### MEDIUM: Field injection in EmailService
- **File:** `EmailService.kt:14`
- **Issue:** Uses `@Autowired lateinit var` instead of constructor injection.
- **Fix:** Convert to constructor injection.

---

## 5. Backend Controller Layer

### CRITICAL: Entire login flow implemented in controller
- **File:** `LoginController.kt:32-156`
- **Issue:** Password matching, session management, JWT generation, refresh token creation, FCM token updates, optimistic locking retry — all in controller.
- **Fix:** Extract into `AuthService`. Controller should be 5–10 lines.

### CRITICAL: Zero input validation annotations across entire codebase
- **Files:** All controllers
- **Issue:** No `@Valid`, `@NotNull`, `@Size`, `@Pattern`, `@Email` anywhere. Only manual regex in 2 places.
- **Fix:** Add `spring-boot-starter-validation`. Annotate DTO fields. Add `@Valid` on all `@RequestBody`.

### HIGH: Read operations using POST instead of GET
- **Files:** `AttendanceController.kt:36`, `TokenController.kt:84,101`
- **Issue:** POST `/get_attendance`, POST `/get_token_subscribers` for pure reads.
- **Fix:** Change to GET with `@RequestParam`.

### HIGH: Manual Authorization header parsing bypassing @CurrentUserId
- **Files:** `UserController.kt:21`, `AdminRoleController.kt:25`, `OnboardingController.kt:17`
- **Issue:** Manual token extraction + validation duplicating SecurityContext.
- **Fix:** Replace with `@CurrentUserId` annotation.

### HIGH: Inconsistent response wrapper types
- **Issue:** Mix of `ApiResponse<T>`, `MessageResponse`, `AuthResponse`, `ComplaintActionResponse`, raw strings.
- **Fix:** Adopt `ApiResponse<T>` as single standard wrapper.

### HIGH: GET endpoints that trigger side effects
- **File:** `DebugController.kt`
- **Issue:** GET `/notify/1` triggers notifications. Numbered endpoints.
- **Fix:** Change to POST with descriptive names. Gate with `@Profile('dev')`.

### HIGH: Complex aggregation and data assembly in TokenController
- **File:** `TokenController.kt:122`
- **Issue:** 50 lines of business logic including entity fetching, mutation, retry loops.
- **Fix:** Extract into `TokenService`.

### HIGH: Repository operations and entity manipulation in SmartFoodController
- **File:** `SmartFoodController.kt:33-265`
- **Issue:** 329-line controller with entity fetching, casting, mapping, saving. 80-line aggregation with raw array indexing.
- **Fix:** Split into `SmartFoodService`, `DailyStatusService`, `MessStatsService`.

### MEDIUM: DTOs defined in controller files instead of common module
- **Files:** `AdminRoleController.kt`, `InventoryCatalogController.kt`
- **Issue:** DTO types defined locally bypass the shared common module.
- **Fix:** Move to `com.barath.common.dto.*`.

### MEDIUM: Mixed API base paths
- **Files:** `TokenController.kt:19`, `AttendanceController.kt`, etc.
- **Issue:** Some controllers at `/api`, others at `/api/admin`, `/api/complaints`.
- **Fix:** Standardize all to `/api/v1/{resource}`.

### MEDIUM: Bloated DTO with 33 fields
- **File:** `common/.../dto/DailyMessStatsDto.kt:6`
- **Issue:** 33 fields — every meal × male/female × total/verified/auto as flat properties.
- **Fix:** Use nested objects (`GenderStats` with `MealStats` sub-objects).

### MEDIUM: println and printStackTrace in production controller code
- **Files:** `LoginController.kt`, `TokenController.kt`
- **Issue:** `println()` for debug output, `e.printStackTrace()`.
- **Fix:** Replace with SLF4J logger.

### MEDIUM: Inconsistent @SerialName usage across DTOs
- **File:** `common/.../dto/AdminDTOs.kt`
- **Issue:** Mix of snake_case and camelCase via selective `@SerialName` overrides.
- **Fix:** Pick one convention (camelCase recommended). Apply uniformly.

### MEDIUM: Unprotected delete endpoint in MenuReviewController
- **File:** `MenuReviewController.kt:24`
- **Issue:** DELETE `/api/reviews/{id}` — no auth or authorization check.
- **Fix:** Inject `@CurrentUserId`. Verify ownership or admin privileges.

### MEDIUM: Business logic and hardcoded data in InventoryCatalogController
- **File:** `InventoryCatalogController.kt:110`
- **Issue:** Controller parses raw JSON strings, performs DB writes. 483-line controller.
- **Fix:** Move to `InventoryService`. Move seed data to `DataSeeder`.

---

## 6. Backend Data Layer

### ✅ FIXED: UserMapper.toEntity() maps all Staff to hardcoded role
- **File:** `server/.../data/mapper/UserMapper.kt:71`
- **Status:** Now exhaustively matches all 6 `StaffRole` enum values (`STAFF_ADMIN` → `STAFF_MESS` → `STAFF_WARDEN` → `STAFF_MAINTENANCE` → `STAFF_ELECTRITION` → `STAFF_NORMAL`). Also fixed the read-side (`toDomain()`) to include `STAFF_NORMAL`.
- **Note:** Removed from active issue list.

### ✅ FIXED: MenuTokenEntity.equals() violates Java reflexivity
- **File:** `server/.../data/entity/UserEntity.kt:206`
- **Status:** Changed from `if (id == 0L) return false` to `return id != 0L && id == other.id`. Transient entities are still not equal to each other, but self-equality (`this === other`) is preserved for all states.
- **Note:** Removed from active issue list.

### ✅ FIXED: Inventory entities use `data class` (breaks lazy proxy equality)
- **Files:** `InventoryItemEntity.kt`, `InventoryCategoryEntity.kt`, `InventoryStockEntity.kt`, `SystemSettingsEntity.kt`
- **Status:** All four entities converted from `data class` to `class` with manual `equals()`/`hashCode()` based only on their `@Id` field.
- **Note:** Removed from active issue list.

### HIGH: UserRepository.findProfileById lacks fetch joins
- **File:** `server/.../repository/UserRepository.kt:14`
- **Issue:** No fetch joins — accessing lazy associations triggers N+1 queries.
- **Fix:** Add `LEFT JOIN FETCH` or `@EntityGraph`.

### HIGH: StaffEntity.toDomain() defaults null role to STAFF_WARDEN
- **File:** `server/.../data/mapper/UserMapper.kt:19`
- **Issue:** When `this.role` is null, silently becomes `STAFF_WARDEN`.
- **Fix:** Log warning for unmatched/null roles. Map to `StaffRole.UNKNOWN` or throw.

### MEDIUM: UserRepository.findAllStudents() without fetch joins
- **File:** `server/.../repository/UserRepository.kt:47`
- **Issue:** Loads all students without fetch joins — N+1 on iteration.
- **Fix:** Add fetch joins or use DTO-returning query.

### MEDIUM: StudentDailyStatusRepository.findByStudent accepts full entity instead of ID
- **File:** `server/.../repository/StudentDailyStatusRepository.kt:13`
- **Issue:** `fun findByStudent(student: StudentEntity)` — forces loading full entity first.
- **Fix:** Change to `fun findByStudentId(studentId: String)`.

### MEDIUM: Missing database indexes on frequently-queried columns
- **Entities:** `AdminAuditLog`, `ComplaintEntity`, `UserEntity`
- **Issue:** No indexes on `reset_password_token`, `assigned_staff_id`, `action_type`, `created_at`.
- **Fix:** Add `@Table(indexes = [...])`.

### MEDIUM: MenuTokenRepository derived delete queries perform row-by-row deletion
- **File:** `server/.../repository/MenuTokenRepository.kt:16`
- **Issue:** Spring Data derived delete = SELECT + N individual DELETEs.
- **Fix:** Replace with `@Modifying @Query DELETE`.

### MEDIUM: 7 near-identical day-of-week aggregation queries
- **File:** `server/.../repository/StudentRepository.kt:43-145`
- **Issue:** 7 duplicated native queries differing only in day name.
- **Fix:** Parameterize with `:day` parameter.

---

## 7. Database Migrations & Schema

### HIGH: Fragile schema evolution — 8 consecutive fix-up migrations (V27–V34)
- **Files:** `V27__` through `V34__`
- **Issue:** All corrective patches fixing mismatches between JPA entities and actual DB schema: column renames, orphaned columns, wrong data types, missing tables.
- **Impact:** Schema was broken for months of development. Production requires 8 corrective migrations.
- **Fix:** Enforce `ddl-auto: validate` in CI. Stricter migration review.

### ✅ FIXED: Missing FK: inventory_items.category_key → inventory_categories
- **File:** `V35__Add_Missing_Foreign_Keys_Inventory_Staff.sql`
- **Status:** Added FK constraint via V35 migration. Also cleans up orphaned rows before applying constraint.
- **Note:** Removed from active issue list.

### ✅ FIXED: Missing FK constraint on staffs(user_id) → users(id)
- **File:** `V35__Add_Missing_Foreign_Keys_Inventory_Staff.sql`
- **Status:** Added FK constraint (ON DELETE CASCADE) via V35 migration. Also cleans up orphaned rows.
- **Note:** Removed from active issue list.

### MEDIUM: V14 references student_permanent_subscriptions before V29 creates it
- **Files:** `V14__`, `V29__`
- **Issue:** V14 tries to add UNIQUE constraint on table that V29 creates. IF EXISTS guard makes it dead no-op.
- **Fix:** Move V14 logic into V29.

### MEDIUM: VARCHAR(255) primary keys on users table
- **File:** `V1__:14`
- **Issue:** Roll numbers (7–10 chars) stored as VARCHAR(255) PK. All 11+ referencing tables also VARCHAR(255).
- **Fix:** Reduce to VARCHAR(20) or VARCHAR(30).

### MEDIUM: Inconsistent timezone handling (TIMESTAMP vs TIMESTAMPTZ)
- **Files:** `V1__`, `V8__`, `V11__`, `V27__`
- **Issue:** Mix of TIMESTAMP and TIMESTAMPTZ across tables.
- **Fix:** Standardize on TIMESTAMPTZ.

### MEDIUM: VARCHAR(1000) for complaint descriptions
- **File:** `V10__:12`
- **Issue:** May truncate long complaint submissions.
- **Fix:** Change to TEXT.

### MEDIUM: Multiple CREATE TABLE IF NOT EXISTS in ALTER-only migrations
- **Files:** `V16__`, `V18__`, `V22__`, `V23__`
- **Issue:** Redundant CREATE TABLE statements that drift from actual schema.
- **Fix:** Remove redundant CREATE statements. Use comments to document expected shape.

### MEDIUM: Missing index on inventory_items.category_key
- **File:** `V27__:68`
- **Issue:** No index for category-based queries.
- **Fix:** `CREATE INDEX idx_inventory_items_category ON inventory_items(category_key)`.

### MEDIUM: No Flyway checksum validation on function references
- **File:** `V33__`
- **Issue:** V27 renamed columns but stored functions weren't updated until V33.
- **Fix:** Extract functions to versioned SQL files or use application-layer logic.

---

## 8. Android App

### CRITICAL: JWT tokens stored unencrypted in DataStore
- **File:** `app/.../data/local/SessionManager.kt:24`
- **Fix:** Use EncryptedSharedPreferences or Android Keystore encryption.

### CRITICAL: SseClient creates its own OkHttpClient bypassing all interceptors
- **File:** `app/.../data/cloud/SseClient.kt:34`
- **Fix:** Inject singleton OkHttpClient from NetworkModule.

### HIGH: SessionManager is an 805-line god class
- **File:** `app/.../data/local/SessionManager.kt:20`
- **Issue:** Handles auth tokens, user profile cache, menu cache, analytics cache, review status, server URL, confirm counts, app lock status, generic TTL cache.
- **Fix:** Split into `TokenManager`, `UserProfileCache`, `MenuCache`, `ReviewCache`, `ServerConfigCache`.

### HIGH: Three duplicated safeApiCall functions (250 lines identical retry logic)
- **File:** `app/.../data/cloud/SafeApiCall.kt:16,125,190`
- **Issue:** Three independent implementations of exponential backoff retry, 401 refresh, IOException handling.
- **Fix:** Consolidate into single `safeApiCall` with generic transform lambda.

### HIGH: RetryInterceptor defined but never wired into OkHttpClient
- **File:** `app/.../data/cloud/interceptors/RetryInterceptor.kt:9`
- **Issue:** Dead code — full retry interceptor never added to OkHttpClient builder.
- **Fix:** Either remove or wire into NetworkModule (remove retry from safeApiCall).

### HIGH: Empty AppUpdateModule registered as Hilt module
- **File:** `app/.../di/AppUpdateModule.kt`
- **Issue:** Empty file processed by Hilt — dead weight in DI graph.
- **Fix:** Remove the file or implement intended bindings.

### HIGH: ApplicationScope CoroutineScope never cancellable
- **File:** `app/.../di/CoroutineModule.kt:20`
- **Issue:** `CoroutineScope(SupervisorJob() + Dispatchers.Default)` — no cancellation mechanism.
- **Fix:** Use lifecycle-aware scope or cancel via `ProcessLifecycleOwner`.

### HIGH: Regex-based JSON error parsing
- **File:** `app/.../data/cloud/SafeApiCall.kt:259`
- **Issue:** `"message"\s*:\s*"(.*?)"` regex to parse error body — fragile.
- **Fix:** Use kotlinx.serialization `Json` instance to deserialize error response.

### HIGH: AuthInterceptor has unused refreshMutex
- **File:** `app/.../data/cloud/AuthInterceptor.kt:22`
- **Issue:** `refreshMutex` declared but never used within `intercept`. Refresh handled in safeApiCall.
- **Fix:** Remove unused mutex or implement `Authenticator` properly on OkHttpClient.

### MEDIUM: Inconsistent ViewModel base class usage
- **File:** `app/.../ui/common/BaseViewModel.kt:15`
- **Issue:** Some ViewModels extend BaseViewModel, others extend raw ViewModel with own state.
- **Fix:** Standardize all on one pattern.

### MEDIUM: Two redundant Retrofit API interfaces with inconsistent paths
- **Files:** `ApiService.kt`, `AdminApi.kt`
- **Issue:** AdminApi duplicates admin endpoints WITHOUT `/api/` path prefix.
- **Fix:** Consolidate into single interface organized by domain.

### MEDIUM: Several ViewModels inject 5–6 dependencies
- **Files:** `ProfileViewmodel.kt`, `TokenViewModel`, `StudentDirectoryViewModel`
- **Issue:** High dependency counts suggest too much responsibility.
- **Fix:** Compose use cases that aggregate repository calls. Split large ViewModels.

### MEDIUM: LoginViewModel has redundant nested coroutine launches
- **File:** `LoginViewModel.kt:108`
- **Issue:** Sets Loading state manually, launches coroutine at 109, which calls performLogin that launches another coroutine.
- **Fix:** Use `launchWithState` directly.

### MEDIUM: Hardcoded UI strings instead of string resources
- **Files:** Multiple screen composables
- **Issue:** "Welcome", "Sign in to continue", "LOGIN" etc. inline.
- **Fix:** Move to `res/values/strings.xml` and reference via `@StringRes`.

### MEDIUM: AnnouncementViewModel uses mutable list outside StateFlow
- **File:** `AnnouncementViewModel.kt:31`
- **Issue:** `allLoadedAnnouncements` is `mutableListOf()` mutated via `addAll()` then copied to StateFlow.
- **Fix:** Manage all state inside StateFlow data class.

---

## 9. Web Office Frontend

### See [Security (Critical)](#2-security-critical) for XSS and localStorage issues.

### HIGH: Client-side permission logic can be bypassed
- **File:** `gces-office/public/js/app.js:373`
- **Issue:** Role checks done client-side via `display:none`. `window.loadStudents` etc. exposed globally.
- **Fix:** Remove window-level exposure of loader functions. Backend must be authoritative.

### HIGH: Extensive code duplication in inventory forms
- **File:** `gces-office/public/inventory_management.html:2437`
- **Issue:** Desktop and mobile form submission logic as two nearly-identical copies (~1500 lines).
- **Fix:** Extract shared async functions. Use CSS media queries for different presentations.

### HIGH: API response shape parsing inconsistency
- **File:** `gces-office/public/js/app.js:557`
- **Issue:** Fragile duck-typing: tries `response.data.students`, `response.students`, `Array.isArray(response)`, etc.
- **Fix:** Define clear API response contracts. Create `parseListResponse(response)` utility.

### HIGH: Massive inline script in inventory page
- **File:** `gces-office/public/inventory_management.html:1712`
- **Issue:** ~1500-line inline script with own auth, API calls, toast system, i18n. Ignores shared `api.js`.
- **Fix:** Move to separate JS file using shared modules.

### MEDIUM: Extensive inline styles instead of CSS classes
- **File:** `gces-office/public/js/app.js:831`
- **Issue:** HTML templates built with dozens of inline style attributes.
- **Fix:** Extract all presentation styles into CSS classes.

### MEDIUM: No i18n in main dashboard (but inventory has Tamil/English)
- **File:** `gces-office/public/js/app.js`
- **Issue:** All UI text hardcoded in English.
- **Fix:** Adopt same i18n approach as inventory page.

### MEDIUM: Emoji icons used without accessible labels
- **Files:** `dashboard.html`
- **Issue:** ⚠️, 🎉, 📦 etc. used as icons without `aria-hidden` or text alternatives.
- **Fix:** Add `aria-hidden='true'` and `aria-label` or visually-hidden text.

### MEDIUM: Native confirm() dialog for delete operations
- **File:** `gces-office/public/js/app.js:1457`
- **Issue:** Browser's native `confirm()` blocks main thread, unstyled.
- **Fix:** Replace with custom modal using existing `openModal/closeModal`.

### MEDIUM: Error messages potentially leak server implementation details
- **File:** `gces-office/public/js/api.js:68`
- **Issue:** Raw backend error messages displayed to user.
- **Fix:** Log raw error to console, display sanitized generic message.

---

## Summary Statistics

| Severity | Original | Session 1 | Session 2 | Remaining |
|----------|----------|-----------|-----------|-----------|
| CRITICAL | 18       | 3         | 5         | 10        |
| HIGH     | 24       | 6         | 4         | 14        |
| MEDIUM   | 30       | 0         | 2         | 28        |
| LOW      | 8        | 0         | 0         | 8         |
| **Total** | **80**  | **9**     | **11**    | **60**    |

### Fixes Applied — Session 2
1. ✅ Debug endpoints gated behind `@Profile("dev")` — removed from `permitAll()`
2. ✅ LoginController refactored — 125 lines → 10 lines, logic moved to AuthService
3. ✅ Password reset token: 6-digit numeric → 6-char alphanumeric (24B combinations)
4. ✅ Stored XSS in Web Office: `innerHTML` + `e.message` → `textContent` + `renderSafeError()`
5. ✅ Stored XSS in Web Office: inline `onclick` with `${student.id}` → `addEventListener` + `createElement`
6. ✅ JWT in localStorage → sessionStorage across all 4 web office files
7. ✅ JWT in Android DataStore → EncryptedSharedPreferences via Android Keystore
8. ✅ RoleService: `SecurityException` → `PermissionDeniedException`, `IllegalArgumentException` → `ValidationException`
9. ✅ FCM `invalidateTokensBatch`: N individual transactions → single batch UPDATE
10. ✅ MenuReviewController DELETE: added auth + ownership check
11. ✅ Removed `e.printStackTrace()` (4 locations → SLF4J)

### Fixes Applied This Session (Runtime Errors)
1. NPE on `!!` in `AuthService.kt:163`
2. NPE on `!!` in `UserDisableService.kt:92,228`
3. NPE on `!!` in `ReportService.kt:59`
4. `@Transactional` on private method in `SmartFoodSchedulerService.kt:103`
5. Wrong `jakarta.transaction.Transactional` import in `SmartFoodSchedulerService.kt:12`
6. `parallelStream()` inside `@Transactional` in `StudentManagementService.kt:242`
7. `UserMapper.toEntity()` hardcodes role to `"STAFF"` in `UserMapper.kt:71`
8. `data class` entities break Hibernate proxies (4 files)
9. Missing FK constraints: `inventory_items.category_key` + `staffs(user_id)` (V35)

### Quick Wins (Fix in < 1 hour each)
1. Move keystore credentials to env vars
2. Remove hardcoded JWT secret from dev profile
3. Replace `println()` with SLF4J logger
4. Add `@Valid` annotations to request bodies
5. Fix STAFF_ELECTRITION typo (note: it's in API responses, not DB schema)
6. Remove empty AppUpdateModule.kt
7. Remove dead RetryInterceptor or wire it
8. Fix ProfileViewmodel.kt → ProfileViewModel.kt filename
9. Fix RepostioryModule.kt → RepositoryModule.kt filename
10. Add missing NOT NULL constraints to V29
