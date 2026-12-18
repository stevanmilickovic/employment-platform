---
name: employment-postgres-integration-tests
description: Configure, write, or run explicitly requested PostgreSQL integration tests for the Employment Platform backend using Testcontainers and Maven Failsafe.
---

# PostgreSQL integration tests

Use this skill when the task explicitly calls for integration-test setup, coverage, or execution. Normal development uses unit tests.

- Use Java 21 and mirror the relevant production package under `backend/src/test/java`. Name integration tests `*IT` and use JUnit Jupiter and AssertJ.
- Reuse `PostgresIntegrationTestConfiguration` with `@SpringJUnitConfig`. Spring manages a disposable PostgreSQL container and applies the production Liquibase master changelog. Use the container datasource for all database access. Keep its PostgreSQL image pinned.
- Import only the beans needed for the scenario. For JPA coverage, configure entity management against the same datasource and run it after Liquibase. Use a JPA transaction manager for those tests. Avoid booting the full application unless the behavior requires it.
- Keep fixtures small, preserve seeded IDs, and roll back test-managed writes where possible. Flush and clear JPA state before asserting a persisted result. Isolate committed writes and use bounded waits for concurrency checks.
- Use `PostgresMigrationIT` for the fresh-schema check. When testing an upgrade, seed the previous schema and assert that the migration preserves the relevant records.

From the repository root, run the selected suite with Docker available:

```sh
mvn -B -ntp -f backend/pom.xml -Pintegration-tests -Dit.test=PostgresMigrationIT verify
```

Check fresh results in `backend/target/failsafe-reports`. Report execution counts and any Docker blocker. A compiled test or skipped container run does not verify the SQL.
