# Backend Test Database Incident Prevention

Date: 2026-09-29  
Scope: automated backend test infrastructure only

## Incident

During the B03 verification, an unqualified `mvn test` started a full Spring context against the developer-configured Neon PostgreSQL database. Flyway observed that the database was at V50 and applied the repository's already-existing V51, V52 and V53 migrations before the run was stopped. No rollback, repair, clean or follow-up database inspection was attempted.

No database host, database name, username, password or other secret is reproduced here.

## Root cause

- `backend/pom.xml` previously supplied no test Spring profile, no isolated datasource and no Maven test-database boundary.
- `src/test/resources` did not exist.
- The Spring integration tests use `@SpringBootTest` without `@ActiveProfiles`. `BackendApplicationTests` was the first observed database context in the interrupted run; the many other `*PostgresTests` contexts had the same inherited datasource behavior.
- With no active profile, `application.yaml` was authoritative. It imports optional developer-local `.env` files and binds the application datasource from `DB_URL`, `DB_USERNAME` and `DB_PASSWORD`.
- The ignored `backend/.env` was present and declared those property names. Its values were not read during this prevention task. Process-level datasource/profile variables were not present when reconstructed, so the repository's optional local property import was the available default datasource source.
- `application.yaml` explicitly enables Flyway and binds its URL using `FLYWAY_URL` with `DB_URL` as fallback. Flyway therefore targeted the same configured external database during Spring context initialization.
- Existing tests that generated disposable schema names isolated tables only within the selected database. They did not isolate the PostgreSQL server/database itself.
- No repository CI test configuration was found. Before this change, any CI job running `mvn test` with a persistent datasource in its environment could reproduce the same behavior.

## Prevention

`mvn test` now has three test-only safety layers:

1. Maven Surefire activates the `test` profile and supplies a deliberately invalid `jdbc:halerp-test-isolation:required` URL for both the application datasource and Flyway. If test bootstrapping is missing, startup fails closed instead of falling back to developer configuration.
2. `application-test.yaml` repeats that fail-closed sentinel, keeps Hibernate at `ddl-auto=validate`, keeps Flyway clean disabled, disables bootstrap/provisioning/provider transport, and explicitly requires test database isolation.
3. A test-classpath-only Spring `EnvironmentPostProcessor` runs before context refresh. It refuses startup without the `test` profile, starts one disposable PostgreSQL 17 Testcontainer for the Maven test JVM, and installs that container's URL and credentials at highest property-source precedence for both the application datasource and Flyway. Machine environment variables and Maven/system datasource overrides therefore cannot select an external database.

The processor and Testcontainers dependency exist only in test scope and are not packaged as production behavior.

## Test datasource and Flyway strategy

- Plain unit tests do not start Spring and therefore do not start PostgreSQL.
- Tests that start a Spring application context share one disposable `postgres:17-alpine` container within that Maven JVM.
- Flyway remains enabled because the repository's persistence and migration tests depend on the PostgreSQL migration chain. It migrates only the disposable container.
- Hibernate continues to validate the migrated schema; schema generation is not enabled.
- Existing per-test disposable schemas remain valid as a second isolation layer inside the disposable database.
- If Docker is unavailable, Spring integration tests fail during container bootstrap before application datasource or Flyway creation. They never fall back to `.env` or another persistent datasource.

## Verification

Focused guard tests cover:

- refusal when the explicit test profile is absent, before the database provider is requested;
- actual Spring factory registration of the test environment processor;
- displacement of fake external application datasource and Flyway URLs with isolated settings;
- an unusable datasource/Flyway sentinel in the test profile;
- Flyway enabled and clean disabled for the isolated database;
- rejection of a non-PostgreSQL isolation provider URL.

`TestDatabaseIsolationSpringBootTests` is the isolated persistence smoke test. It verifies the active profile, isolation marker, disposable database name and initialized Flyway instance when Docker is available.

## Commands executed safely

- Static `git`, `rg`, `dir`, `type`, `findstr`, `jar` and `javap` inspection of repository configuration, tests and locally cached dependency metadata.
- Focused `mvn -Dtest=TestDatabaseSafetyTests test` attempts. The first stopped at POM validation; the next stopped while the configured artifact mirror was unavailable. Neither reached test startup.
- Focused offline `mvn -o -Dtest=TestDatabaseSafetyTests test` during implementation; the final run passed 5 tests with 0 failures and 0 errors.
- Local `docker version` and `docker image inspect postgres:17-alpine`; both reported that Docker is not installed.

## Deliberately not executed

- full `mvn test` or `mvn clean test`;
- `TestDatabaseIsolationSpringBootTests`, because the required local Docker infrastructure is unavailable;
- any application startup outside the focused test harness;
- any connection, query, migration, repair, clean or rollback against Neon or another external PostgreSQL database;
- any provider/external integration call.

## Remaining limitation

Developers and CI must provide a working Docker-compatible container runtime and access to the pinned PostgreSQL image for Spring persistence tests. Without it, the suite fails safe. Once that infrastructure is available, run `TestDatabaseIsolationSpringBootTests` first, then the broader backend suite; the guard remains active for both.

Migration added: none.
