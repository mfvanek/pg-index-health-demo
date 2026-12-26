# CLAUDE.md

Demo of the [pg-index-health](https://github.com/mfvanek/pg-index-health) library: plain Java, Spring Boot (Java), Spring Boot (Kotlin) and reactive Spring Boot (WebFlux + R2DBC) modules sharing Liquibase migrations from `db-migrations`. The three Spring Boot modules must keep feature parity.

## Rules

- **Never stage or commit** unless explicitly asked.
- The `demo` schema contains **intentional** problems. Never fix them; document them in test assertions.
- Null safety: `@NullMarked` or `@NonNull`/`@Nullable` from `org.jspecify` (NullAway fails the build).
- Use `List.of()`/`Set.of()`/`Map.of()`, not `Collections.*` or `Arrays.asList`. In tests use AssertJ only.
- In `pg-index-health-spring-boot-r2dbc-demo`, run library checks on `Schedulers.boundedElastic()`: they are blocking. JDBC is allowed there only for Liquibase.
- Library versions are managed via BOMs; don't pin individual artifacts.

## Verification Order

After any change, go to the next step only when the previous one is green. Tests need Docker (Testcontainers).

```bash
# 1. Static analysis (detekt fixes formatting in place)
./gradlew checkstyleMain checkstyleTest pmdMain pmdTest spotbugsMain spotbugsTest forbiddenApis detekt detektMain detektTest --parallel --continue
# 2. Tests only
./gradlew test --parallel --continue
# 3. Full build with coverage and mutation testing (or `check` without mutation testing)
./gradlew build --parallel --max-workers=2 --continue
```

SQL migrations are linted in CI with SQLFluff (`.github/linters/.sqlfluff`).

## Updating pg-index-health

1. Bump `pg-index-health-bom` in `buildSrc/src/main/kotlin/pg-index-health-demo.java-common-deps.gradle.kts` and `version` in the root `build.gradle.kts`.
2. Apply the library's migration guide (`doc/migration` in its repository).
3. If there are new checks, update `DatabaseStructureStaticAnalysisTest` in **all modules** to expect their findings.

Custom checks extend `AbstractCheckOnHost` and live in test sources (`checks/custom`). When adding one, increment `CUSTOM_CHECKS_COUNT` in that test.
