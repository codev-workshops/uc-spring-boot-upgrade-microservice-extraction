# License Compliance Report

## Scan Metadata

| Field | Value |
|---|---|
| **Repository** | `codev-workshops/uc-spring-boot-upgrade-microservice-extraction` |
| **Gradle Wrapper Version** | `7.4` (`gradle-7.4-bin.zip`) |
| **JDK / Target** | OpenJDK 17 (`sourceCompatibility` / `targetCompatibility` = `11`) |
| **License Report Plugin** | `com.github.jk1.dependency-license-report` `2.5` (`./gradlew generateLicenseReport`) |
| **SBOM Plugin** | `org.cyclonedx.bom` `1.7.4` (`./gradlew cyclonedxBom`, CycloneDX schema `1.4`) |
| **Configurations Scanned (`generateLicenseReport`)** | `runtimeClasspath`, `testRuntimeClasspath` (201 resolved modules) |
| **Configurations Scanned (`cyclonedxBom`)** | All resolvable configurations — `runtimeClasspath`, `testRuntimeClasspath`, `compileClasspath`, `jacocoAnt`, `jacocoAgent`, etc. (210 resolved components) |
| **Build Configuration Note** | Added `group = 'io.spring'` in `build.gradle` so `cyclonedxBom` generates a valid root PackageURL (`pkg:maven/io.spring/uc-spring-boot-upgrade-microservice-extraction@0.0.1-SNAPSHOT`) and passes CycloneDX 1.4 schema validation. |

## Executive Summary

- **Strong Copyleft (GPL/AGPL/SSPL-only): 0 dependencies.** No dependency requires compliance with GPL, AGPL, or SSPL without a permissive or weak-copyleft dual-license alternative.
- **Medium Risk: 4 runtime dependencies** requiring attention:
  - `org.glassfish:javax.json:1.0.4` (`CDDL-1.1 OR GPL-2.0-only`) — pulled transitively into `runtimeClasspath` by `graphql-java:17.3 -> org.antlr:antlr4:4.9.2`.
  - `org.antlr:ST4:4.3` (`Unknown / Unlicensed` in Maven POM) — pulled transitively into `runtimeClasspath` by `graphql-java:17.3 -> org.antlr:antlr4:4.9.2` (upstream is BSD-3-Clause, but POM omits `<licenses>`).
  - `ch.qos.logback:logback-classic:1.2.10` and `ch.qos.logback:logback-core:1.2.10` (`EPL-1.0 OR LGPL-2.1`) — standard Spring Boot logging runtime dependency; weak copyleft.
- **Low Risk: 17 dependencies** (2 runtime Jakarta EE APIs under `EPL-2.0 OR GPL-2.0-with-classpath-exception`, 1 test-only `LGPL-2.1-or-later OR Apache-2.0` dependency, 6 test-only `EPL-2.0` JUnit artifacts, 4 build-only `EPL-2.0` JaCoCo artifacts, 1 build-only `GPL-2.0-with-classpath-exception OR MIT` annotation jar, and 3 runtime `BSD-4-Clause` dependencies).
- **Permissive / Expected Majority:** 190 of 210 BOM components (90.5%) are strictly permissive (`Apache-2.0`, `MIT`, `BSD-3-Clause`, `BSD`, `Bouncy Castle Licence`, `Unicode/ICU License`, `CC0-1.0`), including all direct dependencies called out in `build.gradle` (Spring Boot, MyBatis, DGS, Flyway, JJWT, Joda-Time, SQLite JDBC, REST Assured, Selenium, TestNG, ExtentReports, HttpClient5, Lombok, Mockito, GraphQL-Java).

## License Distribution Summary

Counts below are from the CycloneDX 1.4 SBOM (`build/reports/bom.json`, **210 components**) segmented by highest-impact scope (`Runtime` = in `runtimeClasspath`, `Test-only` = only in `testRuntimeClasspath`, `Build/Other` = compile/plugin configurations such as `jacoco*` or `compileClasspath`).

| License (SPDX / Declared) | Category | Runtime | Test-only | Build/Other | Total |
|---|---|---:|---:|---:|---:|
| `Apache-2.0` | Permissive | 95 | 65 | 1 | 161 |
| `MIT` | Permissive | 6 | 6 | 1 | 13 |
| `EPL-2.0` | Weak Copyleft | 0 | 6 | 4 | 10 |
| `BSD-3-Clause` | Permissive | 3 | 3 | 3 | 9 |
| `BSD-4-Clause` | Permissive (Advertising Clause) | 3 | 0 | 0 | 3 |
| `Bouncy Castle Licence` | Permissive (MIT-like) | 0 | 3 | 0 | 3 |
| `EPL-2.0 OR GPL-2.0-with-classpath-exception` | Dual (Weak Copyleft / GPL+CPE) | 2 | 0 | 0 | 2 |
| `EPL-1.0 OR LGPL-2.1` | Dual (Weak Copyleft) | 2 | 0 | 0 | 2 |
| `CDDL-1.1 OR GPL-2.0-only` | Dual (Weak Copyleft / Copyleft) | 1 | 0 | 0 | 1 |
| `LGPL-2.1-or-later OR Apache-2.0` | Dual (Weak Copyleft / Permissive) | 0 | 1 | 0 | 1 |
| `GPL-2.0-with-classpath-exception OR MIT` | Dual (GPL+CPE / Permissive) | 0 | 0 | 1 | 1 |
| `BSD licence` (`antlr-runtime`) | Permissive | 1 | 0 | 0 | 1 |
| `Unicode/ICU License` (`icu4j`) | Permissive | 1 | 0 | 0 | 1 |
| `CC0-1.0` (`reactive-streams`) | Public Domain Dedication | 1 | 0 | 0 | 1 |
| `Unknown / Unlicensed` (`org.antlr:ST4:4.3`) | Unknown | 1 | 0 | 0 | 1 |
| **Total** | | **116** | **84** | **10** | **210** |

> **Reconciliation with `generateLicenseReport` (201 modules):** `dependency-license-report` scans only `runtimeClasspath` and `testRuntimeClasspath` (so it omits the 14 build/compile-only artifacts such as `org.jacoco.*`, `org.checkerframework:checker-compat-qual`, and `asm-*` pulled by JaCoCo/plugins) and includes 5 non-code BOM/platform POM entries (`jackson-bom:2.13.1`, `graphql-dgs-platform:4.9.21`, `graphql-dgs-platform-dependencies:4.3.1`, `junit-bom:5.8.2`, and the `kotlinx-coroutines-core:1.5.2` Gradle metadata variant) that carry no JAR or license metadata. `dependency-license-report` also records only one license per dual-licensed artifact and inspects embedded `META-INF/LICENSE` text, which produces 3 false-positive differences noted below.

## Flagged Dependencies

| Dependency Coordinates | Scope & Dependency Path | License (CycloneDX BOM / License Report) | Risk Level | Rationale |
|---|---|---|---|---|
| `org.glassfish:javax.json:1.0.4` | **Runtime** (`graphql-dgs-spring-boot-starter:4.9.21` → `graphql-java:17.3` → `org.antlr:antlr4:4.9.2`) | `CDDL-1.1 OR GPL-2.0-only` / `Dual license consisting of the CDDL v1.1 and GPL v2` | **Medium** | Shipped in production runtime. GPL-2.0-only without Classpath Exception is unacceptable for proprietary distribution; must elect CDDL-1.1 (weak file-level copyleft requiring source availability for modified CDDL files and notice retention). Unnecessarily pulled in because `graphql-java:17.3` depends on the full `antlr4` compiler instead of `antlr4-runtime`. |
| `org.antlr:ST4:4.3` | **Runtime** (`graphql-dgs-spring-boot-starter:4.9.21` → `graphql-java:17.3` → `org.antlr:antlr4:4.9.2`) | `Unknown / Unlicensed` / `None` | **Medium** | Shipped in production runtime with missing `<licenses>` metadata in its Maven POM (inherits from `oss-parent` without a license block). Upstream StringTemplate 4 is BSD-3-Clause, but automated compliance gates will fail without verification or removal. |
| `ch.qos.logback:logback-classic:1.2.10` | **Runtime** (`spring-boot-starter-web` → `spring-boot-starter-logging:2.6.3`) | `EPL-1.0 OR LGPL-2.1` / `GNU Lesser General Public License` | **Medium** | Shipped in production runtime. Both options are weak copyleft; `dependency-license-report` reports only LGPL-2.1. Requires electing EPL-1.0 (recommended) or fulfilling LGPL-2.1 obligations if distributed. |
| `ch.qos.logback:logback-core:1.2.10` | **Runtime** (`spring-boot-starter-web` → `spring-boot-starter-logging:2.6.3`) | `EPL-1.0 OR LGPL-2.1` / `GNU Lesser General Public License` | **Medium** | Same as `logback-classic` above; core runtime logging dependency under weak copyleft dual license. |
| `jakarta.annotation:jakarta.annotation-api:1.3.5` | **Runtime** (`spring-boot-starter-web` → `spring-boot-starter:2.6.3`) | `EPL-2.0 OR GPL-2.0-with-classpath-exception` / `GPL2 w/ CPE` | **Low** | Expected Jakarta EE specification API. Dual-licensed under EPL-2.0 and GPLv2 with Classpath Exception; safe for unmodified runtime use. |
| `jakarta.servlet:jakarta.servlet-api:4.0.4` | **Runtime** (`graphql-dgs-spring-boot-starter:4.9.21` → `graphql-dgs-spring-webmvc-autoconfigure:4.9.21`) | `EPL-2.0 OR GPL-2.0-with-classpath-exception` / `GPL2 w/ CPE` | **Low** | Expected Jakarta EE Servlet API. Dual-licensed under EPL-2.0 and GPLv2 with Classpath Exception; safe for unmodified runtime use. |
| `org.antlr:antlr4:4.9.2` | **Runtime** (`graphql-dgs-spring-boot-starter:4.9.21` → `graphql-java:17.3`) | `BSD-4-Clause` / `The BSD License` | **Low** | CycloneDX classifies ANTLR's POM license URL as `BSD-4-Clause` (original BSD with advertising clause, which is GPL-incompatible and adds an attribution requirement in advertising materials). Also pulls in `ST4` and `javax.json` unnecessarily at runtime. |
| `org.antlr:antlr4-runtime:4.9.2` | **Runtime** (`graphql-dgs-spring-boot-starter:4.9.21` → `graphql-java:17.3`) | `BSD-4-Clause` / `The BSD License` | **Low** | Classified as `BSD-4-Clause` by CycloneDX (upstream ANTLR 4 is BSD-3-Clause; POM license metadata is ambiguous). |
| `dk.brics.automaton:automaton:1.11-8` | **Runtime** (`graphql-dgs-spring-boot-starter:4.9.21` → `graphql-dgs-mocking:4.9.21` → `javafaker:1.0.2` → `generex:1.0.2`) | `BSD-4-Clause` / `BSD` | **Low** | Classified as `BSD-4-Clause` by CycloneDX; pulled into runtime via `graphql-dgs-mocking` / `javafaker`. |
| `net.java.dev.jna:jna:5.13.0` | **Test-only** (`webdrivermanager:5.6.2` → `docker-java-transport-httpclient5:3.3.4`) | `LGPL-2.1-or-later OR Apache-2.0` / `LGPL-2.1-or-later` | **Low** | Dual-licensed with permissive `Apache-2.0` and scoped strictly to `testRuntimeClasspath` (not packaged in production artifacts). `dependency-license-report` surfaces only LGPL-2.1-or-later. |
| `org.junit.jupiter:junit-jupiter{,-api,-engine,-params}:5.8.2` (4 artifacts) | **Test-only** (`spring-boot-starter-test:2.6.3`) | `EPL-2.0` / `Eclipse Public License v2.0` | **Low** | Weak copyleft (`EPL-2.0`), but strictly test-only and never distributed in production artifacts. |
| `org.junit.platform:junit-platform-{commons,engine}:1.8.2` (2 artifacts) | **Test-only** (`spring-boot-starter-test:2.6.3`) | `EPL-2.0` / `Eclipse Public License v2.0` | **Low** | Weak copyleft (`EPL-2.0`), strictly test-only. |
| `org.jacoco:org.jacoco.{agent,ant,core,report}:0.8.7` (4 artifacts) | **Build-only** (`jacoco` Gradle plugin) | `EPL-2.0` / *(not in license report)* | **Low** | Weak copyleft (`EPL-2.0`), build-time code coverage tool only; never distributed. |
| `org.checkerframework:checker-compat-qual:2.0.0` | **Build-only** (compile/plugin configuration) | `GPL-2.0-with-classpath-exception OR MIT` / *(not in license report)* | **Low** | Dual-licensed with permissive `MIT` and not present on `runtimeClasspath`. |

### Tooling Discrepancies / Informational Notes (Not Compliance Violations)

| Dependency Coordinates | Scope | BOM License | License Report Output | Explanation |
|---|---|---|---|---|
| `org.apache.tomcat.embed:tomcat-embed-core:9.0.56` | **Runtime** | `Apache-2.0` | `CDDL-1.0` | False positive in `dependency-license-report`: Tomcat is licensed under `Apache-2.0`, but its `META-INF/LICENSE` appends third-party notices for bundled Java EE XML schemas (CDDL-1.0). |
| `jakarta.activation:jakarta.activation-api:1.2.2` | **Test-only** | `BSD-3-Clause` | `GPL2 w/ CPE` | Eclipse Distribution License 1.0 (BSD-3-Clause) per POM; `dependency-license-report` matched secondary license text in `META-INF/LICENSE.md`. |
| `jakarta.xml.bind:jakarta.xml.bind-api:2.3.3` | **Test-only** | `BSD-3-Clause` | `GPL2 w/ CPE` | Eclipse Distribution License 1.0 (BSD-3-Clause) per POM; `dependency-license-report` matched secondary license text in `META-INF/LICENSE.md`. |
| 5 BOM/Platform POM artifacts (`jackson-bom:2.13.1`, `graphql-dgs-platform:4.9.21`, `graphql-dgs-platform-dependencies:4.3.1`, `junit-bom:5.8.2`, `kotlinx-coroutines-core:1.5.2` metadata variant) | **Runtime / Test** | *(excluded from BOM)* | `None` | Metadata-only POM / Gradle Module Metadata entries with no compiled code or JAR; safe to ignore via a `dependency-license-report` exclude filter. |

## Recommended Actions

1. **`org.glassfish:javax.json:1.0.4`, `org.antlr:ST4:4.3`, and `org.antlr:antlr4:4.9.2` (Medium — single fix removes all three):**
   - **Preferred (during Spring Boot / DGS upgrade):** Upgrade `graphql-dgs-spring-boot-starter` (and `graphql-java` to `>= 18.x`/`20.x`), which no longer pulls the full `org.antlr:antlr4` compiler into runtime (only `antlr4-runtime` is required).
   - **Short-term mitigation:** If staying on `graphql-dgs-spring-boot-starter:4.9.21`, test excluding `org.antlr:antlr4` from `graphql-dgs-spring-boot-starter` (keeping `org.antlr:antlr4-runtime`) and verify all GraphQL schema parsing/execution tests pass. If `javax.json` or `ST4` must remain, document election of **CDDL-1.1** for `javax.json` (retain unmodified JAR and license notice) and document **BSD-3-Clause** verification from the upstream ANTLR ST4 repository (`https://github.com/antlr/stringtemplate4/blob/master/LICENSE.txt`) for `ST4`.
2. **`ch.qos.logback:logback-classic:1.2.10` and `ch.qos.logback:logback-core:1.2.10` (Medium):**
   - Document election of **EPL-1.0** (rather than LGPL-2.1) in your organization's third-party license notice / OSS policy, and keep Logback unmodified as an external JAR.
   - If corporate policy prohibits EPL-1.0 in distributed artifacts, exclude `spring-boot-starter-logging` and switch to `spring-boot-starter-log4j2` (`Apache-2.0`).
3. **`jakarta.annotation:jakarta.annotation-api:1.3.5` and `jakarta.servlet:jakarta.servlet-api:4.0.4` (Low):**
   - Verify and record that the **EPL-2.0** license or the **GPLv2 Classpath Exception** applies (both are valid for unmodified standard Jakarta API JARs); no code changes needed.
4. **`org.antlr:antlr4-runtime:4.9.2` and `dk.brics.automaton:automaton:1.11-8` (Low):**
   - Confirm upstream license text (`antlr4-runtime` is BSD-3-Clause upstream despite CycloneDX mapping the generic POM URL to `BSD-4-Clause`; `dk.brics.automaton` is BSD-3-Clause/BSD). Include standard BSD attribution in `NOTICE`/third-party notices if distributing binaries. Note: `automaton` is only present via `graphql-dgs-mocking` — consider excluding `graphql-dgs-mocking` from production runtime if mocking is not used in production.
5. **`net.java.dev.jna:jna:5.13.0` (Low — Test-only):**
   - Elect **Apache-2.0** under its dual license (`LGPL-2.1-or-later OR Apache-2.0`). No action needed for production distribution since it is scoped to `testImplementation`.
6. **`org.junit.*` and `org.jacoco.*` (Low — Test/Build-only):**
   - No remediation required; `EPL-2.0` test and build tooling dependencies are not packaged into the Spring Boot JAR/container. Confirm CI/release pipelines do not bundle test dependencies.
7. **`org.checkerframework:checker-compat-qual:2.0.0` (Low — Build-only):**
   - Elect **MIT** under its dual license; not packaged at runtime.
8. **CI License Gate Hygiene (Optional):**
   - If adding `./gradlew checkLicense` to CI, configure `LicenseBundleNormalizer` / `ExcludeTransitiveDependenciesFilter` or an explicit `allowedLicensesFile` in `licenseReport` to handle dual-license elections (EPL-1.0, Apache-2.0, MIT) and ignore BOM-only POM entries and the `tomcat-embed-core` `META-INF/LICENSE` false positive.
