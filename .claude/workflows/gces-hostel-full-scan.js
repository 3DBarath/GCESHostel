export const meta = {
  name: 'gces-hostel-full-scan',
  description: 'Full project scan for weak architecture, code issues, and bad practices',
  phases: [
    { title: 'Architecture & Design', detail: 'Module structure, coupling, configuration, deployment' },
    { title: 'Server Code Quality', detail: 'Services, entities, repos, controllers, API design, error handling' },
    { title: 'Security Audit', detail: 'Auth, JWT, roles, rate limiting, input validation' },
    { title: 'Android & Web App', detail: 'Android architecture, UI patterns, web app quality' },
    { title: 'Database & Migrations', detail: 'Schema design, queries, index usage, migration quality' },
    { title: 'Synthesis', detail: 'Adversarial verify, prioritize, and combine all findings' },
  ],
}

const SCHEMA = {
  type: 'object',
  properties: {
    findings: {
      type: 'array',
      items: {
        type: 'object',
        properties: {
          title: { type: 'string' },
          severity: { type: 'string', enum: ['critical', 'high', 'medium', 'low'] },
          category: { type: 'string' },
          file: { type: 'string' },
          line: { type: 'integer' },
          description: { type: 'string' },
          impact: { type: 'string' },
          recommendation: { type: 'string' },
        },
        required: ['title', 'severity', 'category', 'description', 'impact', 'recommendation'],
      },
    },
    summary: { type: 'string' },
  },
  required: ['findings', 'summary'],
}

phase('Architecture & Design')
const archResult = await agent(`
You are a software architecture expert. Review the GCESHostel project at /home/barath/IdeaProjects/GCESHostel.

## What to analyze

1. **Build system** — Read build.gradle.kts, settings.gradle.kts, gradle/libs.versions.toml, gradle.properties
2. **Module structure** — How the 3 modules (server, app, common) depend on each other. Is there unnecessary coupling?
3. **Configuration** — Read application.yml/properties, Dockerfile/docker-compose.yml, app.env, deploy.sh
4. **Documentation** — Is there README.md? How is the project documented?
5. **Deployment pipeline** — deploy.sh, scripts/, fastlane/
6. **Monolith assessment** — Is the server a monolith? Could it benefit from modularization?
7. **Package organization** — Look at package structure in server/src/main/kotlin/
8. **API structure** — How are controllers organized? Is there versioning?

For each finding, include the file path (repo-relative), severity (critical/high/medium/low), category (architecture/design/maintainability/best-practice), and concrete recommendations.

Be thorough but focused. Return at least 5 findings.
`, {
  label: 'Architecture & Design',
  phase: 'Architecture & Design',
  schema: SCHEMA,
})

// Parallel: Server deep-dive in 3 agents
phase('Server Code Quality')
const [serverServiceResult, serverApiResult, serverDataResult] = await pipeline(
  ['services', 'controllers', 'data-layer'],
  (area) => {
    if (area === 'services') {
      return agent(`
You are a backend code quality expert. Review the server service layer at /home/barath/IdeaProjects/GCESHostel/server/src/main/kotlin/

## What to analyze

1. **Service classes** — Read all files in com/barath/gceshostelserver/service/ — look for:
   - God services (too many responsibilities)
   - Transaction management (@Transactional usage — missing or wrong propagation)
   - Exception handling (are checked exceptions wrapped? Are custom exceptions used?)
   - Code duplication across services
   - Long methods (>30 lines)
   - Null safety issues (!! usage, unchecked nullable access)
   - Logging practices
   - Async operation handling

2. **Focus on the largest services first**: AuthService, AdminService, TokenService, MenuService, ComplaintService, ReportService

Read key files and report concrete issues with line numbers.
`, {
        label: 'Service layer review',
        phase: 'Server Code Quality',
        schema: SCHEMA,
      })
    }
    if (area === 'controllers') {
      return agent(`
You are a REST API design expert. Review the server controllers at /home/barath/IdeaProjects/GCESHostel/server/src/main/kotlin/com/barath/gceshostelserver/controller/

Also review DTOs at /home/barath/IdeaProjects/GCESHostel/common/src/main/kotlin/com/gceshostel/data/dto/

## What to analyze

1. **Controller quality** — Read 6-8 controllers (pick the most complex ones). Look for:
   - Business logic in controllers (should be in services)
   - Missing or inconsistent validation (@Valid, @NotNull)
   - HTTP method usage (GET for mutations? POST for reads?)
   - Response entity usage (consistent response types?)
   - Error response consistency
   - Endpoint URI naming conventions (RESTful?)
   - Missing API versioning
   - Parameter validation
   - Duplicated endpoint patterns

2. **DTO quality** — Read common/src/main/kotlin/ DTOs. Look for:
   - DTO-per-use-case vs bloated shared DTOs
   - Missing validation annotations
   - Serializable hygiene
   - Unused fields

Report concrete issues with file paths and line numbers.
`, {
        label: 'Controllers & API review',
        phase: 'Server Code Quality',
        schema: SCHEMA,
      })
    }
    if (area === 'data-layer') {
      return agent(`
You are a data access and JPA expert. Review the server data layer at /home/barath/IdeaProjects/GCESHostel/server/src/main/kotlin/com/barath/gceshostelserver/data/

Also review entities, repositories, and the UserMapper.

## What to analyze

1. **Entities** — Read at least 8-10 entity files. Look for:
   - Lazy vs eager loading issues (N+1 query risks)
   - Missing indexes on foreign keys
   - Cascade type usage (risks of unintended deletes/updates)
   - equals()/hashCode() implementation on entities
   - Entity relationship design (bidirectional vs unidirectional, orphan removal)
   - Column type choices (are enums mapped correctly? TEXT vs VARCHAR?)

2. **Repositories** — Read 6-8 repositories. Look for:
   - Missing @Query hints (complex queries that could be optimized)
   - Custom query methods that could cause N+1
   - Missing fetch joins
   - Repository method naming clarity

3. **Mapper** — Check UserMapper for mapping patterns

Report concrete issues with file paths and line numbers.
`, {
        label: 'Data layer review',
        phase: 'Server Code Quality',
        schema: SCHEMA,
      })
    }
  }
)

phase('Security Audit')
const securityResult = await agent(`
You are a security expert reviewing a Spring Boot + Android application. Review at /home/barath/IdeaProjects/GCESHostel

## What to analyze

1. **Authentication** — Read:
   - server/src/main/kotlin/.../security/JwtUtils.kt
   - server/src/main/kotlin/.../security/JwtAuthenticationFilter.kt
   - server/src/main/kotlin/.../security/SecurityConfig.kt
   - server/src/main/kotlin/.../security/SecurityService.kt
   - server/src/main/kotlin/.../security/RateLimitInterceptor.kt
   - server/src/main/kotlin/.../controller/AuthController.kt

   Look for:
   - JWT secret strength and storage
   - Token expiration handling
   - Refresh token rotation
   - Password storage (BCrypt? encoding?)
   - Password complexity requirements
   - Rate limiting bypasses
   - Session management issues
   - CSRF protection (disabled?)
   - CORS configuration

2. **Authorization** — Look at:
   - Role hierarchy and permission model
   - Method-level security annotations (@PreAuthorize, @Secured)
   - Missing authorization checks on endpoints
   - Horizontal privilege escalation risks

3. **Input validation** — Check for:
   - @Valid usage on request bodies
   - SQL injection risks in native queries
   - Path traversal in file operations (if any)
   - XSS prevention

4. **Android app security** — Look at:
   - app/src/main/kotlin/.../data/api/ApiClient.kt or similar
   - SSL pinning?
   - Token storage (DataStore? SharedPreferences? Encrypted?)
   - Logging of sensitive data

Read actual files and report concrete issues with line numbers.
`, {
  label: 'Security audit',
  phase: 'Security Audit',
  schema: SCHEMA,
})

phase('Android & Web App')
const [appResult, webResult] = await pipeline(
  ['android', 'web'],
  (area) => {
    if (area === 'android') {
      return agent(`
You are an Android architecture expert. Review the Android app at /home/barath/IdeaProjects/GCESHostel/app/src/main/kotlin/com/barath/gceshostel/

## What to analyze

1. **Architecture** — Read:
   - di/ — Hilt module setup. Are there too many modules? Proper scoping?
   - domain/ — Use case separation. Are use cases single-responsibility?
   - data/ — Repository pattern. API client setup (Retrofit). Cache strategy.
   
2. **State management** — Read 3-4 ViewModel files. Look for:
   - StateFlow vs LiveData usage
   - State hoisting patterns
   - Cancellation handling in coroutines
   - ViewModelScope usage
   - Memory leak risks

3. **UI patterns** — Read 3-4 screen composables. Look for:
   - Large composable functions (should be broken down)
   - Missing error states / loading states
   - Proper string resource usage (vs hardcoded strings)
   - Preview functions missing
   - Proper navigation patterns

4. **Network layer** — Read API client files. Look for:
   - Error handling in Retrofit calls
   - Timeout configuration
   - Token interceptor
   - Response caching
   - SSE client implementation quality

5. **DataStore / local storage** — Look at datastore usage
   - Sensitive data being stored without encryption?

Read actual files and report concrete issues with line numbers.
`, {
        label: 'Android app review',
        phase: 'Android & Web App',
        schema: SCHEMA,
      })
    }
    if (area === 'web') {
      return agent(`
You are a web application quality expert. Review the web office app at /home/barath/IdeaProjects/GCESHostel/gces-office/

## What to analyze

1. **Architecture** — Read:
   - js/app.js, js/api.js, js/auth.js, js/config.js
   
2. **Code quality** — Look for:
   - Duplicated code patterns
   - Hardcoded values
   - Error handling in API calls
   - Security concerns (token storage in localStorage/sessionStorage?)
   - XSS vulnerabilities
   - Proper use of async/await vs callbacks
   - DOM manipulation patterns
   
3. **UI analysis** — Read 3-4 HTML pages. Look for:
   - Accessibility issues
   - Responsive design problems
   - Inline styles vs CSS classes
   - Hardcoded text (i18n readiness)

Report concrete issues with file paths and line numbers.
`, {
        label: 'Web app review',
        phase: 'Android & Web App',
        schema: SCHEMA,
      })
    }
  }
)

phase('Database & Migrations')
const dbResult = await agent(`
You are a database design and SQL expert. Review the GCESHostel database schema at /home/barath/IdeaProjects/GCESHostel/server/src/main/resources/db/migration/

Also read entity files at /home/barath/IdeaProjects/GCESHostel/server/src/main/kotlin/com/barath/gceshostelserver/data/entity/

## What to analyze

1. **Migrations** — Read all V*.sql files (34 migrations). Look for:
   - Schema evolution quality — are destructive changes (DROP, ALTER without fallback) done safely?
   - Missing NOT NULL constraints where appropriate
   - Inconsistent naming conventions (snake_case vs camelCase? singular vs plural?)
   - Missing foreign key constraints
   - Missing indexes on frequently queried columns
   - Default value choices
   - Data type choices (UUID vs serial for PK? VARCHAR length limits?)
   - Migration ordering and dependencies
   - Column size consistency across related tables

2. **Schema design** — Analyze the overall schema:
   - Normalization level
   - Redundant columns
   - Audit trail design (who created/updated, when)
   - Soft delete patterns
   - Enum storage
   - Composite key usage

3. **Performance** — Look for:
   - Missing composite indexes for common query patterns
   - Tables that will grow large without adequate indexing
   - TEXT usage vs VARCHAR for performance
   - Join column indexing

Read actual migration files and entity annotations. Report concrete issues.
`, {
  label: 'Database & migration review',
  phase: 'Database & Migrations',
  schema: SCHEMA,
})

// Collect all findings — pipeline returns individual objects, not arrays
phase('Synthesis')
const allFindings = [
  ...(archResult?.findings || []),
  ...(serverServiceResult?.findings || []),
  ...(serverApiResult?.findings || []),
  ...(serverDataResult?.findings || []),
  ...(securityResult?.findings || []),
  ...(appResult?.findings || []),
  ...(webResult?.findings || []),
  ...(dbResult?.findings || []),
]

log(`Total raw findings before verification: ${allFindings.length}`)

// Adversarial verification — kill findings that don't hold up
const verified = await pipeline(
  allFindings.filter(Boolean),
  (finding) => agent(`
You are an adversarial reviewer. Your job is to REFUTE the following finding if possible.

Finding: "${finding.title}"
Severity: ${finding.severity}
Category: ${finding.category}
File: ${finding.file}
Description: ${finding.description}

Can this finding be refuted? Check:
1. Is the premise actually true? (the file might not have that issue)
2. Is this truly a problem or is it a reasonable design choice?
3. Is the impact overstated?

Search for the actual code at /home/barath/IdeaProjects/GCESHostel/${finding.file} to verify before judging.

Respond with: shouldKeep (true if valid, false if refuted) and a brief reason.
`, {
    label: `Verify: ${finding.title.substring(0, 40)}`,
    phase: 'Synthesis',
    schema: {
      type: 'object',
      properties: {
        shouldKeep: { type: 'boolean' },
        reason: { type: 'string' },
        adjustedSeverity: { type: 'string', enum: ['critical', 'high', 'medium', 'low'] },
      },
      required: ['shouldKeep', 'reason'],
    },
  })
)

const keptFindings = []
for (let i = 0; i < allFindings.length; i++) {
  if (verified[i]?.shouldKeep !== false) {
    keptFindings.push({
      ...allFindings[i],
      severity: verified[i]?.adjustedSeverity || allFindings[i].severity,
    })
  }
}

log(`Kept ${keptFindings.length}/${allFindings.length} findings after adversarial verification`)

// Count by severity
const critical = keptFindings.filter(f => f.severity === 'critical').length
const high = keptFindings.filter(f => f.severity === 'high').length
const medium = keptFindings.filter(f => f.severity === 'medium').length
const low = keptFindings.filter(f => f.severity === 'low').length

const byCategory = {}
for (const f of keptFindings) {
  byCategory[f.category] = (byCategory[f.category] || 0) + 1
}

const topFindings = keptFindings
  .sort((a, b) => {
    const order = { critical: 0, high: 1, medium: 2, low: 3 }
    return (order[a.severity] || 99) - (order[b.severity] || 99)
  })

return {
  totalFindings: keptFindings.length,
  severityCounts: { critical, high, medium, low },
  byCategory,
  findings: topFindings,
}
