# GCES Hostel

> Hostel operations platform for GCES — token & meal planning, attendance, complaints, announcements, and role-based administration across Android, Spring Boot API, and a Firebase-hosted web office.

[![Kotlin 2.2.0](https://img.shields.io/badge/Kotlin-2.2.0-7F52FF?logo=kotlin)](https://kotlinlang.org)
[![AGP 8.12.0](https://img.shields.io/badge/AGP-8.12.0-3DDC84?logo=android)](https://developer.android.com/build)
[![Spring Boot 3.5.1](https://img.shields.io/badge/Spring%20Boot-3.5.1-6DB33F?logo=springboot)](https://spring.io/projects/spring-boot)
[![Java 21](https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk)](https://openjdk.org/projects/jdk/21/)
[![PostgreSQL 16](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql)](https://www.postgresql.org)
[![Version 1.14.1](https://img.shields.io/badge/version-1.14.1-blue)](./gradle.properties)

---

## Table of Contents

- [Problem Statement & Solution](#problem-statement--solution)
- [Architecture & Data Flow](#architecture--data-flow)
- [Tech Stack](#tech-stack)
- [Module & Directory Structure](#module--directory-structure)
- [API Reference](#api-reference)
- [Database & Storage](#database--storage)
- [Prerequisites & Local Dev Quickstart](#prerequisites--local-dev-quickstart)
- [Configuration & Environment Variables](#configuration--environment-variables)
- [CI/CD & Deployment](#cicd--deployment)
- [Troubleshooting](#troubleshooting)

---

## Problem Statement & Solution

**Bottleneck.** Hostel mess-token booking, daily attendance, meal confirmations, complaints, and announcements were fragmented across spreadsheets, paper logs, and ad-hoc messaging — no single source of truth, no audit trail, and no offline-resilient client.

**Solution.** GCES Hostel centralizes these workflows:

| Persona | What they get |
|---|---|
| **Resident student** | One app to view weekly menu, book/cancel meal tokens, mark attendance, confirm next-day meals, file complaints, and receive announcements in real time (SSE + FCM). |
| **Mess / warden / maintenance staff** | Scoped dashboards and subscriber lists by department / year / gender; complaint triage by role. |
| **Head / Dept. head / Admin** | Student lifecycle (add / edit / promote / disable), announcements, token halt/closing control, reports, and inventory catalog. |
| **DEV_ADMIN** | System monitoring, sync health, incremental cloud-sync controls, and app-update gating. |

Core workflows are specified and test-oracled in [`docs/WORKFLOWS.md`](./docs/WORKFLOWS.md) (WF-HAPPY / NEG / ALT / BOUND / ABUSE / STATE / INTEG) and role semantics in [`docs/roles-and-permissions.html`](./docs/roles-and-permissions.html).

---

## Architecture & Data Flow

```mermaid
flowchart TB
    subgraph Clients
        APP["Android App\nKotlin • Compose • Hilt • Retrofit/OkHttp\nSSE • EncryptedSharedPreferences"]
        WEB["gces-office Web\nFirebase Hosting • Vanilla JS\nsessionStorage auth"]
    end

    subgraph Server["Spring Boot API  (server module)"]
        CTRL["Controllers\n/auth • /admin • /tokens • /menu\n/complaints • /reviews • /inventory ..."]
        SVC["Services\nAuth • Token • Menu • Complaint\nAnnouncement • Inventory • Sync"]
        SEC["Security\nJWT (JJWT) • BCrypt • RoleHierarchy\nRateLimitInterceptor • CORS"]
        SSE["SSE\nSseEmitterManager / SseController"]
        MON["Monitoring\nActuator • Micrometer/Prometheus\nTelegramNotifier • PerformanceMonitorAspect"]
        SCHED["Scheduling\n@EnableScheduling • ShedLock (JDBC)\nSmartFoodScheduler • Sync jobs"]
    end

    subgraph Data["Persistence"]
        PG[("PostgreSQL 16\nFlyway 48 migrations\nHikariCP")]
        FLYWAY["Flyway validate\nbaseline-on-migrate"]
    end

    subgraph Infra["External"]
        FCM["Firebase Admin SDK\nFCM push"]
        MAIL["Brevo SMTP relay"]
        TG["Telegram Bot\ncrash / lifecycle alerts"]
    end

    APP -- "HTTPS / JSON\nJWT Bearer" --> CTRL
    WEB -- "HTTPS / JSON\nJWT Bearer" --> CTRL
    APP -- "text/event-stream" --> SSE
    CTRL --> SVC --> PG
    SVC --> FCM
    SVC --> MAIL
    MON --> TG
    SCHED --> PG
    SEC --> CTRL
    FLYWAY --> PG
```

**Request lifecycle (authenticated):** `OkHttp interceptors (Auth • CircuitBreaker • Retry) → JwtAuthenticationFilter → SecurityConfig authorizeHttpRequests → Controller → Service (@Transactional) → JPA Repository → PostgreSQL → FCM/SSE side-effects after commit`.

**Sync topology:** Local Postgres is primary. When `SYNC_ENABLED=true`, `IncrementalSyncService` replicates to a cloud Postgres via paginated, parameterized queries under ShedLock so only one instance drives sync. Health and drift are exposed through `SyncController` / `SyncDashboardService`.

---

## Tech Stack

| Layer | Technology | Version (pinned) | Source |
|---|---|---|---|
| **Language** | Kotlin | 2.2.0 | [`gradle/libs.versions.toml`](./gradle/libs.versions.toml) |
| **Android build** | Android Gradle Plugin | 8.12.0 | `libs.versions.toml` |
| **Server runtime** | Spring Boot | 3.5.1 | [`server/build.gradle.kts`](./server/build.gradle.kts) |
| **JVM** | Java toolchain | 21 | `server/build.gradle.kts`, `common/build.gradle.kts` |
| **Android target** | compileSdk / targetSdk | 36 / 36, minSdk 24 | [`app/build.gradle.kts`](./app/build.gradle.kts) |
| **Compose** | Compose BOM | 2024.12.01 | `libs.versions.toml` |
| **DI** | Hilt + KSP | 2.57.2 / 2.3.0 | `libs.versions.toml` |
| **Networking (app)** | Retrofit 2.10.0, OkHttp 4.12.0, OkHttp-SSE | — | `libs.versions.toml` |
| **Networking (server)** | Spring MVC, Spring Security, bucket4j rate limiting | — | `server/build.gradle.kts` |
| **Serialization** | kotlinx-serialization-json 1.7.3 + jackson-module-kotlin | — | `libs.versions.toml` |
| **Database** | PostgreSQL 16-alpine, Flyway, HikariCP, Hibernate 6 | — | [`docker-compose.yml`](./docker-compose.yml), `server/build.gradle.kts` |
| **Caching** | Caffeine 3.1.8 | — | `server/build.gradle.kts` |
| **Auth** | JJWT 0.11.5, BCryptPasswordEncoder | — | `server/build.gradle.kts` |
| **Push / Mail** | firebase-admin 9.2.0, Brevo SMTP | — | `server/build.gradle.kts`, `application.properties` |
| **Observability** | Actuator, micrometer-registry-prometheus, ShedLock 6.3.0 | — | `server/build.gradle.kts` |
| **Web office** | Firebase Hosting, vanilla JS | — | [`gces-office/firebase.json`](./gces-office/firebase.json) |
| **Build runner** | Gradle Wrapper | `./gradlew` | [`gradlew`](./gradlew) present |

> Versions above are taken from lockable manifests (`libs.versions.toml`, `gradle.properties`, `build.gradle.kts`, `docker-compose.yml`). No inferred values.

---

## Module & Directory Structure

```
GCESHostel/
├── app/                        # Android application (com.barath.gceshostel)
│   ├── build.gradle.kts        # compileSdk 36, minSdk 24, versionCode/Name from gradle.properties
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/barath/gceshostel/
│       │   ├── MainActivity.kt / HostelApp.kt / NavGraph.kt
│       │   ├── data/
│       │   │   ├── api/        # ApiService.kt, AdminApi.kt (Retrofit interfaces)
│       │   │   ├── cloud/      # SseClient, SseEventHub, SafeApiCall, interceptors, ServerRegistry
│       │   │   ├── local/      # SessionManager, EncryptedTokenStore, DataStore prefs
│       │   │   └── repository/ # TokenRepository, AuthRepositoryImpl, MenuRepositoryImpl, ...
│       │   ├── di/             # NetworkModule, RepositoryModule, DataStoreModule, CoroutineModule
│       │   ├── domain/usecase/ # LoginUseCase, GetWeeklyMenuUseCase, UpdateTokenUseCase, ...
│       │   ├── service/        # GcesMessagingService (FCM), AppLifecycleObserver
│       │   └── ui/
│       │       ├── screen/     # Home, Login, Menu, Token, Attendance, Complaint, Review, ...
│       │       ├── components/ # ExpressiveComponents, CommonComponents, SyncStatusCard
│       │       └── common/     # UiState, UiEvent, BaseViewModel
│       └── res/                # themes, strings, drawables, fonts
│
├── server/                     # Spring Boot API (com.barath.gceshostelserver)
│   ├── build.gradle.kts        # Spring Boot 3.5.1, Java 21, JJWT, Flyway, ShedLock
│   └── src/main/
│       ├── kotlin/.../
│       │   ├── GcesHostelServerApplication.kt  # @EnableScheduling/@EnableAsync + Telegram hooks
│       │   ├── controller/     # 19 controllers (see API Reference)
│       │   ├── service/        # Auth, Token, Menu, Complaint, Announcement, Inventory, ...
│       │   ├── security/       # JwtUtils, JwtAuthenticationFilter, SecurityConfig, Role, RateLimit
│       │   ├── entity/         # JPA entities (users/students, tokens, menus, complaints, ...)
│       │   ├── repository/     # Spring Data JPA repositories
│       │   ├── config/         # SecurityConfig, WebConfig, CacheConfig, ShedLockConfig, ...
│       │   ├── sse/            # SseController, SseEmitterManager
│       │   ├── monitoring/     # SyncController, MonitoringController, TelegramNotifier, aspects
│       │   └── exception/      # GlobalExceptionHandler
│       └── resources/
│           ├── application.properties
│           ├── application-dev.properties
│           └── db/migration/   # V1..V49 Flyway migrations
│
├── common/                     # Shared Kotlin/JVM library
│   ├── build.gradle.kts        # Kotlin JVM + kotlinx-serialization
│   └── src/main/kotlin/com/barath/common/
│       ├── data/               # StaffRole, User, Student, Staff, Review
│       ├── dto/                # ApiResponse, TokenDTOs, MenuDTOs, ComplaintDTOs, ...
│       ├── exception/          # Shared exception types
│       └── config/AppConfig.kt
│
├── gces-office/                # Web admin console (Firebase Hosting)
│   ├── firebase.json
│   ├── public/
│   │   ├── index.html / dashboard.html / students.html / staffs.html
│   │   ├── attendance.html / food.html / complaints.html / inventory_management.html
│   │   ├── js/  (app.js, api.js, config.js)
│   │   └── css/
│   └── .github/
│
├── docs/
│   ├── WORKFLOWS.md            # Canonical workflow / test oracle spec
│   └── roles-and-permissions.html
│
├── scripts/                    # incremental_sync.sh, migrate_from_cloud.sh, sync_to_cloud.sh
├── gradle/libs.versions.toml   # Version catalog (single source of truth)
├── gradle.properties           # appVersion=1.14.1, appVersionCode=49
├── settings.gradle.kts         # include :app, :server, :common
├── docker-compose.yml          # Local Postgres 16
├── deploy.sh                   # bootJar → split → push to GCESJAR for Render
└── fastlane/metadata/          # Play Store listing metadata
```

---

## API Reference

Base URL is injected via `BuildConfig.API_BASE_URL` (release/debug both default to `https://hostel-api.gces.net.in/` with fallbacks in `API_BASE_URLS`). All paths below are relative to that base.

### Authentication

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/login` | No | Authenticate with roll number + password. Returns JWT access + refresh. |
| POST | `/api/auth/refresh` | No (refresh token) | Rotate refresh token, issue new access token. |
| POST | `/api/auth/logout` | JWT | Invalidate current session / refresh token. |
| POST | `/api/auth/forgot-password` | No | Request 6-char alphanumeric reset token via email. |
| POST | `/api/auth/reset-password` | No (reset token) | Validate reset token and set new password. |
| POST | `/api/auth/verify-details` | No | Verify student details during onboarding lookup. |
| POST | `/api/auth/onboarding/complete` | JWT | Complete onboarding profile (completes partial student record). |
| GET | `/api/auth/system/status` | No | System status (maintenance window, min version). |
| GET | `/api/auth/nodue-portal-sso` | JWT (staff) | Render a single-use, signed auto-submit form for the No Due Portal Hostel Office session. |
| GET | `/api/update-config` | No | App update config — `min-required-version`, force-update flag. |

### User & Session

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/user/me` | JWT | Current user profile. |
| POST | `/api/user/fcm-token` | No* | Register/update FCM token (permitAll for bootstrap). |
| GET | `/api/user/my-audit-logs` | JWT | Audit logs for current user. |
| DELETE | `/api/user/my-audit-logs/{logId}` | JWT | Delete own audit log entry. |

### Attendance & Smart Food

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/update_attendance` | NORMAL+ | Mark/update today's attendance (`present: boolean`). |
| POST | `/api/get_attendance` | NORMAL+ | Fetch attendance status for a date. |
| GET | `/api/smart/stats/tomorrow` | NORMAL+ | Confirmation stats for tomorrow. |
| GET | `/api/smart/stats/history` | NORMAL+ | Historical meal confirmation stats. |
| GET | `/api/smart/stats/available-dates` | NORMAL+ | Dates with available stats. |

> Additional SmartFood endpoints live in `SmartFoodController` — see source for `/api/smart/next-day` confirm flow.

### Tokens (Mess tokens)

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/tokens/available` | JWT | Tokens available for a date (`?date=YYYY-MM-DD`). |
| GET | `/api/tokens/weekly` | JWT | Weekly token schedule. |
| GET | `/api/tokens/version` | JWT | Token catalog version (for client caching). |
| GET | `/api/tokens/stats` | JWT | Aggregated token stats by day/token. |
| GET | `/api/tokens/history` | JWT | Current user's token history. |
| POST | `/api/get_token_subscribers` | NORMAL+ | Subscribers for a specific token. |
| POST | `/api/get_token_by_year_dept` | NORMAL+ | Subscribers filtered by year/department. |
| POST | `/api/update_token` | JWT | Book/cancel a token. |
| POST | `/api/admin/tokens/{id}/toggle-halt` | HEAD+ | Halt / unhalt a token. |
| PUT | `/api/admin/tokens/{id}/closing-time` | HEAD+ | Set token closing day/time. |
| GET | `/api/items/debug` | JWT | Debug inventory/items view. |

### Menu

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/menu/weekly` | JWT | Weekly menu. |
| GET | `/api/menu/version` | JWT | Menu version. |
| POST | `/api/menu/weekly` | HEAD (Male)+ | Create/update weekly menu. |
| GET | `/api/menu/today` | JWT | Today's menu. |
| GET | `/api/menu/tomorrow` | JWT | Tomorrow's menu. |
| GET | `/api/menu/{date}` | JWT | Menu for specific date. |

### Complaints

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/complaints/student/create` | JWT | File a complaint. |
| GET | `/api/complaints/student/my-complaints` | JWT | Own complaints. |
| GET | `/api/complaints/admin/all` | JWT (scoped by gender/role) | All complaints in caller's scope (paginated). |
| PUT | `/api/complaints/admin/update-status` | JWT | Update complaint status + remarks (triggers FCM). |

### Reviews

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/reviews` | JWT | Submit a meal review (1–5 + text). |
| DELETE | `/api/reviews/{id}` | JWT (owner) | Delete own review. |
| GET | `/api/reviews/stats` | JWT | Review stats (range). |
| GET | `/api/reviews/stats/today` | JWT | Today's review stats. |
| GET | `/api/reviews/analytics` | JWT | Review analytics. |
| POST | `/api/reviews/analytics/admin` | HEAD_DEPT+ | Admin analytics (range summary). |

### Announcements

| Method | Path | Auth | Description |
|---|---|---|---|
| POST | `/api/announcement` | HEAD_DEPT+ | Create announcement (level ALL/FULL, scoped by dept/year/gender). |
| GET | `/api/announcement` | JWT | Announcements visible to caller. |

### Administration

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/departments` | JWT | List departments. |
| POST | `/api/admin/departments` | HEAD+ | Create department. |
| DELETE | `/api/admin/departments/{code}` | HEAD+ | Delete department. |
| PUT | `/api/admin/roles/update` | HEAD+ | Update user role (`RoleUpdateRequest`). |
| POST | `/api/admin/transfer-access` | HEAD | Transfer HEAD access to another user. |
| POST | `/api/admin/students/promote-cascade` | HEAD | Promote students year+1 (CR reassignment). |
| GET/POST | `/api/admin/manage/**` | HEAD_DEPT+ | Student CRUD (add-single, add-bundle, edit, disable, etc.). |
| POST | `/api/notifications/send` | HEAD_DEPT+ | Send targeted notification. |
| POST | `/api/notifications/broadcast` | HEAD | Broadcast notification. |
| GET | `/api/reports/tokens/monthly` | HEAD_DEPT+ | Monthly token report. |
| GET | `/api/reports/food/monthly` | HEAD_DEPT+ | Monthly food/mess report. |

### Inventory

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/inventory/catalog` | No | Inventory catalog (currently public — see Troubleshooting). |
| POST | `/api/inventory/catalog` | No | Update catalog. |
| GET/POST/PUT/DELETE | `/api/inventory/categories/**` | No | Category CRUD. |
| GET/POST/PUT/DELETE | `/api/inventory/items/**` | No | Item CRUD. |

### Real-time & Monitoring

| Method | Path | Auth | Description |
|---|---|---|---|
| GET | `/api/sse/subscribe` | JWT | SSE event stream (`text/event-stream`). |
| GET | `/api/admin/monitor/metrics` | DEV_ADMIN | Performance metrics. |
| DELETE | `/api/admin/monitor/metrics` | DEV_ADMIN | Clear metrics. |
| GET | `/api/admin/monitor/metrics/slowest` | DEV_ADMIN | Slowest queries/endpoints. |
| GET | `/api/admin/monitor/sync` | DEV_ADMIN | Sync dashboard (shallow). |
| GET | `/api/admin/monitor/sync/deep` | DEV_ADMIN | Sync deep health + drift. |
| POST | `/api/admin/monitor/sync/trigger` | DEV_ADMIN | Trigger incremental sync. |
| POST | `/api/admin/monitor/sync/repair` | DEV_ADMIN | Repair sync drift. |
| POST | `/api/admin/monitor/sync/hard` | DEV_ADMIN | Hard sync (full). |
| GET | `/api/admin/monitor/sync/hard/status` | DEV_ADMIN | Hard sync status. |
| GET | `/api/debug/alive` | No | Liveness probe (`{"status":"UP"}`). |
| GET | `/api/debug/version` | No | App version (`@projectVersion@`). |

Auth hierarchy (low → high): `NONE < NORMAL < HEAD_DEPT < STAFF_* < STAFF_ADMIN < HEAD < DEV_ADMIN` — enforced in [`server/src/main/kotlin/com/barath/gceshostelserver/config/SecurityConfig.kt`](./server/src/main/kotlin/com/barath/gceshostelserver/config/SecurityConfig.kt).

#### Sample payloads

**Login**

```json
// POST /api/login
{ "username": "22CSE045", "password": "your_password_here" }

// 200
{
  "success": true,
  "data": {
    "accessToken": "eyJ...",
    "refreshToken": "eyJ...",
    "user": { "id": "22CSE045", "role": "NORMAL", "onboardingRequired": false }
  }
}
```

**Book a token**

```json
// POST /api/update_token
{ "tokenId": 12, "date": "2026-09-14", "meal": "LUNCH", "gender": "MALE" }
```

**File a complaint**

```json
// POST /api/complaints/student/create
{ "title": "Water shortage", "description": "No water on 2nd floor since morning", "category": "MAINTENANCE" }
```

---

## Database & Storage

- **Engine:** PostgreSQL 16 (`postgres:16-alpine` in `docker-compose.yml`)
- **Migrations:** Flyway, 48 versioned scripts in `server/src/main/resources/db/migration/` (`V1__Initial_Schema.sql` → `V49__Filter_Halted_Tokens_In_Archival.sql`)
- **Strategy:** `spring.jpa.hibernate.ddl-auto=validate` + `spring.flyway.baseline-on-migrate=true` — schema is migration-driven, Hibernate validates only.

### Core entities

| Table | Purpose |
|---|---|
| `students` / `users` | Unified user table (V1 `students` + V3 staff support + V6 register number). PK is roll number / user id string. |
| `refresh_tokens` | JWT refresh tokens with `revoked_at` (V45), expiry. |
| `user_sessions` | Device sessions (`device_info`, `ip_address`). |
| `menu_tokens` / `weekly_menu` | Token definitions and weekly menu with `isHalted` (V16), `closingDay/closingTime` (V46). |
| `student_daily_status` / `daily_mess_stats` | Per-student next-day meal confirmations and aggregated counts. |
| `complaints` | Complaints with status lifecycle (PENDING → IN_PROGRESS → RESOLVED/REJECTED). |
| `menu_reviews` | Meal reviews (1–5, text) referencing `users`. |
| `announcements` | Announcements with level/target scoping. |
| `inventory_categories` / `inventory_items` / `inventory_stock` | Inventory catalog and stock. |
| `departments` | Department codes (V41). |
| `system_settings` | App min version, token versioning. |
| `admin_audit_log` / `notification_log` | Audit trail and notification history. |
| `shedlock` | Distributed scheduler locks (V7). |
| `student_permanent_subscriptions` | Permanent meal subscriptions. |
| `student_token_history` | Archived token history (V15). |
| `daily_system_stats` | Daily aggregates. |

Referential integrity for `inventory_items.category_key` and `staffs(user_id)` was added in `V35__Add_Missing_Foreign_Keys_Inventory_Staff.sql` with orphan cleanup.

### Migration workflow

```bash
# Migrations run automatically on server startup via Flyway.
# To add a migration:
# 1. Create server/src/main/resources/db/migration/V50__Describe_change.sql
# 2. Start the server — Flyway validates checksums and applies in order.
# Never edit an already-applied V*.sql — create a new one.

# Inspect current schema version
./gradlew :server:bootRun --args="--spring.profiles.active=dev"
# check logs for "Successfully applied N migrations"
```

---

## Prerequisites & Local Dev Quickstart

### Prerequisites

| Requirement | Version | Notes |
|---|---|---|
| JDK | 21 | Server & common modules use `JavaLanguageVersion.of(21)` |
| Android Studio | Ladybug+ / with AGP 8.12.0 | `compileSdk 36`, `targetSdk 36` |
| Android SDK | API 36 build-tools | |
| Docker & Docker Compose | Recent | For local Postgres |
| Git | Any | |

> The project uses the **Gradle Wrapper** (`./gradlew`) — do not use a system `gradle` install. This is not a Node project; the `gces-office` web is static HTML/JS deployed via Firebase Hosting. Node is only needed optionally, to preview that static site locally.

### Clone & run (local Postgres + API + Android)

```bash
git clone https://github.com/3DBarath/GCESHostel.git
cd GCESHostel

# 1. Start local PostgreSQL — credentials are defined in docker-compose.yml
docker compose up -d
docker compose ps   # wait for healthy

# 2. Configure env — copy app.env as your local .env (already git-ignored in places)
cp app.env .env
# Edit .env if you want to override DB_URL / JWT_SECRET / mail / telegram (see table below)

# 3. Run the API (dev profile uses a fallback JWT secret if JWT_SECRET is unset)
./gradlew :server:bootRun --args="--spring.profiles.active=dev"
# API on http://localhost:10000  (set PORT env to override)

# 4. In another shell — run Android app (emulator or device via ADB)
./gradlew :app:installDebug
# Or open in Android Studio and Run > app (debug variant uses same prod base URL by default;
# uncomment the 10.0.2.2 / 127.0.0.1 overrides in app/build.gradle.kts for local API)

# 5. gces-office web (optional)
cd gces-office
# Uses Firebase Hosting — serve locally with any static server:
npx serve public   # optional — requires Node only for this static-site preview step
# or: firebase emulators:start  (if firebase-tools installed)
```

### Tests, lint, build

```bash
# All tests (server uses Testcontainers for Postgres)
./gradlew test

# Server tests only
./gradlew :server:test

# Android unit tests
./gradlew :app:testDebugUnitTest

# Android instrumented tests (emulator/device required)
./gradlew :app:connectedDebugAndroidTest

# Full build (all modules)
./gradlew build -x test

# Server bootJar (as deploy.sh does — low-mem flags for constrained hosts)
./gradlew :server:bootJar -x test --no-daemon --max-workers=1 --no-parallel --no-configuration-cache

# Clean
./gradlew clean
```

Workflow specs double as a manual QA checklist: [`docs/WORKFLOWS.md`](./docs/WORKFLOWS.md).

---

## Configuration & Environment Variables

Server loads from `app.env` / `.env` at repo root (via `spring.config.import=optional:file:.env[.properties],optional:file:app.env[.properties]`). All values below are sanitized placeholders.

| Variable | Required | Description |
|---|---|---|
| `DB_URL` | Yes (prod) | JDBC URL, e.g. `jdbc:postgresql://localhost:5432/hosteldb` |
| `DB_USERNAME` | Yes (prod) | DB user |
| `DB_PASSWORD` | Yes (prod) | DB password |
| `JWT_SECRET` | Yes (prod) | HMAC secret (≥32 bytes). Must be set in production (dev fallback in `application-dev.properties` only) |
| `PORT` | No | Server listen port (default `10000`) |
| `MAIL_USERNAME` | No | Brevo SMTP username |
| `MAIL_PASSWORD` | No | Brevo SMTP password |
| `MIN_REQUIRED_VERSION` | No | Minimum app version that may connect — default `1.0.0` |
| `VERIFICATION_API_KEY` | No | Key for `/api/auth/verify-details` — default `REDACTED_VERIFICATION_KEY` |
| `SYNC_ENABLED` | No | Enable incremental cloud sync, default `false` (only on primary instance) |
| `CLOUD_DB_URL` | If sync on | Cloud Postgres JDBC URL for sync source/target |
| `CLOUD_DB_USERNAME` | If sync on | Cloud DB user |
| `CLOUD_DB_PASSWORD` | If sync on | Cloud DB password |
| `TELEGRAM_BOT_TOKEN` | No | Telegram bot token for crash/lifecycle alerts |
| `TELEGRAM_CHAT_ID` | No | Telegram chat/channel ID for alerts |
| `HOSTEL_SSO_SECRET` | For No Due SSO | Shared HMAC secret for the No Due Portal Hostel Office sign-in. Never commit it. |
| `NODUE_PORTAL_URL` | No | No Due Portal base URL, default `https://nodue.gces.net.in` (no trailing slash) |

Server also exposes `app.sync.interval-ms=600000` and `app.sync.batch-size=500` (code defaults in `application.properties`).

**Android `BuildConfig` fields** (in [`app/build.gradle.kts`](./app/build.gradle.kts)):

| Field | Value |
|---|---|
| `API_BASE_URL` | `https://hostel-api.gces.net.in/` |
| `API_BASE_URLS` | Primary + 3 HuggingFace/Render mirrors (failover via `ServerRegistry`/`DynamicBaseUrlInterceptor`) |

> [!WARNING]
> `app/build.gradle.kts` contains a hardcoded `signingConfigs.release` keystore path and passwords. For any fork or CI, move these to environment variables or `~/.gradle/gradle.properties` and do not commit real credentials.

---

## CI/CD & Deployment

### `deploy.sh` — Render / GCESJAR split deploy

`deploy.sh` is the production deploy path for the server JAR on Render's free tier (which has artifact size limits):

```bash
./deploy.sh "Deploy: bump to v1.14.2"
# 1. ./gradlew :server:bootJar -x test --no-daemon --max-workers=1 ...
# 2. Splits server/build/libs/server-1.14.x.jar into 60M chunks (split -b 60M)
# 3. Pushes chunk_* + Dockerfile to 3DBarath/GCESJAR (main) — Render builds from there
```

`VERSION` is read from `gradle.properties` (`appVersion`). The script stops Gradle daemons on exit to reclaim ~2.5 GB.

### Docker (local)

Postgres only is containerized for local dev:

```bash
docker compose up -d        # postgres:16-alpine, wal_level=logical, max_connections=100
docker compose logs -f postgres
docker compose down -v      # also removes postgres_data volume
```

The server itself runs as a plain `bootJar` JVM process (no `Dockerfile` in this repo; the Dockerfile lives in the `GCESJAR` deploy repo).

### gces-office hosting

Static site under `gces-office/public/` is deployed to **Firebase Hosting** (`gces-office/firebase.json`, `public` dir). Deploy via `firebase deploy --only hosting` from `gces-office/`.

### `fastlane/metadata/`

Play Store listing metadata is present for Android releases. No Fastfile is checked in — releases are built via `./gradlew :app:bundleRelease` (or `assembleRelease`) with the `release` signing config.

---

## Troubleshooting

> [!WARNING]
> **Local API not reachable from Android emulator.** The debug `buildConfigField` defaults to the production URL. To hit a local server, uncomment one of the local overrides in `app/build.gradle.kts` (`http://10.0.2.2:7860/` for emulator, `http://127.0.0.1:7860/` for host) and add `android:usesCleartextTraffic` / `network_security_config.xml` already allows cleartext for `10.0.2.2` and `127.0.0.1`.

> [!WARNING]
> **Flyway checksum mismatch / app won't start.** You edited an already-applied `V*.sql`. Never mutate applied migrations — create a new `V50__...sql`. To recover locally: `docker compose down -v && docker compose up -d` (destroys local data) then restart the server.

> [!NOTE]
> **Port already in use on `10000`.** Set `PORT=8080` (or any free port) in `.env` / `app.env` before `./gradlew :server:bootRun`. The server binds to `0.0.0.0:${PORT}`.

> [!WARNING]
> **JWT 401 on every request after a fresh clone.** Production requires `JWT_SECRET` env var. The dev profile fallback (`application-dev.properties`) only applies with `--spring.profiles.active=dev`. Either run with `dev` profile or set `JWT_SECRET` in `.env`.

> [!NOTE]
> **Gradle OOM / system freeze on build.** `gradle.properties` caps workers at 2 and heap at 1536m. On low-RAM machines, use the same low-mem flags as `deploy.sh`: `./gradlew :server:bootJar -x test --no-daemon --max-workers=1 --no-parallel --no-configuration-cache -Dorg.gradle.jvmargs="-Xmx1024m -Xms256m"`.

> [!WARNING]
> **`/api/inventory/**` is public.** `SecurityConfig` currently lists `/api/inventory/**` under `permitAll()` — any unauthenticated client can read/write the catalog. Tracked as WF-ABUSE-03. Restrict to `HEAD_DEPT+` or appropriate staff role before exposing publicly.

> [!NOTE]
> **SSE stream bypasses some OkHttp interceptors on Android.** `SseClient` historically created its own `OkHttpClient`; ensure it is wired through the Hilt singleton so `AuthInterceptor` / `CircuitBreakerInterceptor` apply.

> [!NOTE]
> **CORS wildcard with credentials.** `SecurityConfig.corsConfigurationSource()` sets `allowedOriginPatterns = ["*"]` with `allowCredentials = true`. Browsers may reject this combination. Restrict to explicit origins (e.g., `https://gces-office.web.app`) when tightening for production.

---

*Generated from repository manifests, source, and `docs/WORKFLOWS.md`. Version 1.14.1 (49) — `gradle.properties` / `libs.versions.toml` / `docker-compose.yml` as pinned sources.*
