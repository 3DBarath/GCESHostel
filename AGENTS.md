# AGENTS.md — GCESHostel contributor rules

## Flyway migrations (server)

- **NEVER modify an already-existing file under `server/src/main/resources/db/migration/`.**
  Applied migrations have run on production; editing them does nothing there and
  breaks checksum validation (`spring.flyway` validates applied migrations).
- Every DB change is a **new** file with the next version number:
  `V<N>__Descriptive_Name.sql` (check the highest existing `V*` first).
- To change a function/procedure, use `CREATE OR REPLACE` in the new file.
- Keep the `cleanup_*` maintenance functions consistent with current column names
  (past bug: V27 renamed columns but the cleanup functions still referenced old
  names until V33).
