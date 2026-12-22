# License Compliance Audit Report

**Project:** `uc-spring-boot-upgrade-microservice-extraction` (`io.spring:uc-spring-boot-upgrade-microservice-extraction:0.0.1-SNAPSHOT`)  
**Project License:** MIT License (`LICENSE`)  
**Audit Date:** 2026-12-12  
**Tooling:**
- `com.github.jk1.dependency-license-report` `2.9` (full JSON/HTML license inventory + `checkLicense` policy gate)
- `org.cyclonedx.bom` `2.3.1` (CycloneDX `1.6` SBOM, committed as `sbom.cdx.json`)

**Configurations Scanned:** `compileClasspath`, `runtimeClasspath`, `testCompileClasspath`, `testRuntimeClasspath`, `gatlingCompileClasspath`, `gatlingRuntimeClasspath`

---

## Executive Summary

- **Total resolved components audited:** **327** unique module-version entries across all 6 Gradle configurations (**128** production compile/runtime, **110** test-only, **89** load-test-only via Gatling).
- **Strong copyleft (GPL without Classpath Exception, AGPL):** **0** found in any configuration.
- **Production distribution (`bootJar` / `runtimeClasspath`) status:** **Compliant.** 124 of 128 production components are under permissive licenses (Apache-2.0, MIT, MIT-0, BSD-2/3-Clause, CC0-1.0). The remaining 4 production components (`logback-classic`, `logback-core`, `jakarta.annotation-api`, `jakarta.servlet-api`) are dual-licensed under weak-copyleft Eclipse licenses (`EPL-1.0` / `EPL-2.0`) alongside `LGPL-2.1` or `GPL-2.0-with-classpath-exception`; electing the EPL option (or relying on the Classpath Exception) avoids copyleft propagation for unmodified binary redistribution.
- **Medium-risk findings (3 components — all isolated to non-distributed Gatling load-test scope):**
  1. `io.gatling.highcharts:gatling-charts-highcharts:3.11.5` — **Gatling Highcharts** (restrictive/proprietary chart license).
  2. `com.github.spotbugs:spotbugs-annotations:4.8.6` — **LGPL-2.1-only** (sole-licensed weak copyleft).
  3. `javax.jms:javax.jms-api:2.0.1` — **Missing/unknown license in CycloneDX SBOM** (`dependency-license-report` resolves it to `CDDL-1.0` / `CDDL + GPLv2 with Classpath Exception`).
- **CI Enforcement:** `./gradlew checkLicense` enforces `config/allowed-licenses.json` on every PR via `.github/workflows/ci.yml`. Any newly added GPL, AGPL, LGPL, MPL, CDDL, proprietary, or unlicensed dependency will fail CI.

---

## License Distribution Summary

Counts below reflect the 327 unique module-version components in `sbom.cdx.json` (each component is assigned to its highest-exposure scope bucket: Production > Test-only > Load-test-only).

| License (SPDX / Declared) | Category | Total | % | Production (compile/runtime) | Test-Only | Load-Test-Only (Gatling) |
| --- | --- | ---: | ---: | ---: | ---: | ---: |
| `Apache-2.0` | Permissive | 272 | 83.2% | 111 | 91 | 70 |
| `MIT` | Permissive | 15 | 4.6% | 6 | 4 | 5 |
| `BSD-3-Clause` | Permissive | 8 | 2.4% | 2 | 3 | 3 |
| `EPL-2.0` | Weak Copyleft | 8 | 2.4% | 0 | 8 | 0 |
| `EPL-1.0 OR LGPL-2.1` | Dual (Weak Copyleft) | 4 | 1.2% | 2 | 0 | 2 |
| `Bouncy Castle Licence` | Permissive (Custom / MIT-like) | 4 | 1.2% | 0 | 3 | 1 |
| `BSD-2-Clause` | Permissive | 3 | 0.9% | 1 | 0 | 2 |
| `EPL-2.0 OR GPL-2.0-with-classpath-exception` | Dual (Weak Copyleft / Classpath Exception) | 2 | 0.6% | 2 | 0 | 0 |
| `BSD-2-Clause OR CC0-1.0` | Permissive / Public Domain | 2 | 0.6% | 1 | 0 | 1 |
| `Apache-2.0 OR MIT` | Dual (Permissive) | 1 | 0.3% | 1 | 0 | 0 |
| `CC0-1.0` | Public Domain | 1 | 0.3% | 1 | 0 | 0 |
| `MIT-0` | Permissive | 1 | 0.3% | 1 | 0 | 0 |
| `Apache-2.0 OR LGPL-2.1-or-later` | Dual (Permissive / Weak Copyleft) | 1 | 0.3% | 0 | 1 | 0 |
| `APL2` (Apache-2.0 alias) | Permissive (Non-SPDX label) | 1 | 0.3% | 0 | 0 | 1 |
| `MPL-2.0` | Weak Copyleft (File-level) | 1 | 0.3% | 0 | 0 | 1 |
| `LGPL-2.1-only` | Weak Copyleft (Sole-licensed) | 1 | 0.3% | 0 | 0 | 1 |
| `Gatling Highcharts` | Restrictive / Proprietary | 1 | 0.3% | 0 | 0 | 1 |
| **Missing in SBOM** (`CDDL-1.0` / `GPL-2.0+CE` in POM) | Unknown in SBOM / Weak Copyleft | 1 | 0.3% | 0 | 0 | 1 |
| **Total** | | **327** | **100.0%** | **128** | **110** | **89** |

---

## Compile-Time vs. Runtime vs. Test / Load-Test Scope Obligations

License obligations depend on whether a dependency is merely referenced at compile time, dynamically linked at runtime, packaged into a distributable artifact (`bootJar`), or confined to internal test/load-test harnesses:

- **Production `compileClasspath` + `runtimeClasspath` (packaged into `bootJar`):**
  - Distributed binaries trigger notice, attribution, and copyleft obligations.
  - **Dual-licensed weak copyleft (`logback-classic`, `logback-core`):** Present on both `compileClasspath` and `runtimeClasspath` via `spring-boot-starter-logging`. Under **LGPL-2.1**, static/fat-JAR bundling requires allowing users to relink with modified versions of the LGPL library (which is awkward for an uber-JAR unless using the `EPL-1.0` option). Electing **`EPL-1.0`** avoids LGPL relinking obligations when distributing Logback unmodified.
  - **Dual-licensed Jakarta APIs (`jakarta.annotation-api` on compile+runtime; `jakarta.servlet-api` on runtime only):** Dual-licensed under `EPL-2.0 OR GPL-2.0-with-classpath-exception`. Electing **`EPL-2.0`** (or relying on the Classpath Exception) permits linking and bundling without copyleft propagation to application code.
  - **Compile-only (`org.projectlombok:lombok`):** Present only in `compileClasspath` / `annotationProcessor` (MIT license) and not packaged in `bootJar`.
- **Test-Only (`testCompileClasspath` / `testRuntimeClasspath`):**
  - Never packaged into `bootJar` or shipped to end users. Weak-copyleft (`EPL-2.0` JUnit 5) and dual-licensed (`jna`) dependencies carry no redistribution obligations during internal CI/developer testing.
- **Load-Test-Only (`gatlingCompileClasspath` / `gatlingRuntimeClasspath`):**
  - Added by `io.gatling.gradle` solely for `src/gatling` performance simulations; never runs in `test`, `check`, or `bootJar`. Restrictive (`Gatling Highcharts`), sole-LGPL (`spotbugs-annotations`), `MPL-2.0` (`Saxon-HE`), and SBOM-unlicensed (`javax.jms-api`) artifacts are acceptable **only** while strictly isolated from production distribution.

---

## Flagged Dependencies & Risk Assessment

### Medium Risk (Non-Distributed Load-Test Scope — Monitor & Keep Isolated)

| Dependency | Version | License(s) | Scope | Provenance | Risk & Obligations | Recommended Action |
| --- | --- | --- | --- | --- | --- | --- |
| `io.gatling.highcharts:gatling-charts-highcharts` | `3.11.5` | `Gatling Highcharts` (Restrictive / Proprietary) | `gatlingCompileClasspath`, `gatlingRuntimeClasspath` | Direct via `io.gatling.gradle` plugin | Restricts Highcharts JS usage to Gatling HTML report generation; prohibits redistribution or reuse outside Gatling reports. | Keep strictly confined to `gatling*` scope; never bundle or redistribute Gatling reports/JARs with commercial deliverables. Pinned as a scoped exception in `config/allowed-licenses.json`. |
| `com.github.spotbugs:spotbugs-annotations` | `4.8.6` | `LGPL-2.1-only` | `gatlingCompileClasspath`, `gatlingRuntimeClasspath` | Transitive via `io.gatling:gatling-core-java:3.11.5` | Sole-licensed LGPL-2.1 (no permissive alternative). Would create relinking/source-availability obligations if ever distributed in `bootJar`. | Safe while isolated to `gatling*` load tests. Do **not** add to `implementation` or `runtimeOnly`. Pinned as a scoped exception in `config/allowed-licenses.json`. |
| `javax.jms:javax.jms-api` | `2.0.1` | **Missing in CycloneDX SBOM** (`CDDL-1.0` / `CDDL + GPLv2+CE` in `dependency-license-report`) | `gatlingCompileClasspath`, `gatlingRuntimeClasspath` | Transitive via `io.gatling:gatling-jms:3.11.5` | Missing SPDX/license metadata in CycloneDX SBOM flags as unknown license in SBOM scanners; underlying CDDL/GPLv2+CE is weak copyleft. Project does not use JMS. | Keep isolated to `gatling*` scope (or exclude `io.gatling:gatling-jms` from `gatling` configuration if JMS simulations are not needed). Pinned as a scoped exception in `config/allowed-licenses.json`. |

### Low Risk (Weak Copyleft / Dual-Licensed — Compliant Under Elected Terms or Non-Distributed)

| Dependency | Version | License(s) | Scope | Provenance | Risk & Obligations | Recommended Action |
| --- | --- | --- | --- | --- | --- | --- |
| `ch.qos.logback:logback-classic` | `1.4.14` (prod/test), `1.5.6` (gatling) | `EPL-1.0 OR LGPL-2.1` | Production (`compile` + `runtime`), Test, Gatling | Transitive via `spring-boot-starter-logging` (and `gatling-core`) | Dual-licensed weak copyleft. Electing `EPL-1.0` avoids LGPL relinking rules for unmodified JAR redistribution; requires preserving license notice. | Elect `EPL-1.0`; retain Logback license notices in any distribution. No replacement needed unless organization policy forbids all EPL-1.0 (in which case switch to `spring-boot-starter-log4j2`, Apache-2.0). |
| `ch.qos.logback:logback-core` | `1.4.14` (prod/test), `1.5.6` (gatling) | `EPL-1.0 OR LGPL-2.1` | Production (`compile` + `runtime`), Test, Gatling | Transitive via `logback-classic` | Same as `logback-classic`. | Elect `EPL-1.0`; retain license notices. |
| `jakarta.annotation:jakarta.annotation-api` | `2.1.1` | `EPL-2.0 OR GPL-2.0-with-classpath-exception` | Production (`compile` + `runtime`), Test | Transitive via `spring-boot-starter` | Dual-licensed. `EPL-2.0` allows unmodified binary distribution; `GPL-2.0+CE` permits linking without copyleft propagation. | Elect `EPL-2.0`; retain license notices. No action required. |
| `jakarta.servlet:jakarta.servlet-api` | `6.0.0` | `EPL-2.0 OR GPL-2.0-with-classpath-exception` | Production (`runtime` only), Test | Transitive via `graphql-dgs-spring-webmvc-autoconfigure` | Runtime-only API JAR; same dual-license terms as `jakarta.annotation-api`. | Elect `EPL-2.0`; retain license notices. No action required. |
| `net.sf.saxon:Saxon-HE` | `10.6` | `MPL-2.0` | `gatlingCompileClasspath`, `gatlingRuntimeClasspath` | Transitive via `io.gatling:gatling-core:3.11.5` | File-level weak copyleft; only modified MPL source files require disclosure. Not distributed. | Keep isolated to `gatling*` scope. Pinned as a scoped exception in `config/allowed-licenses.json`. |
| `org.junit.jupiter:*` (4), `org.junit.platform:*` (3), `org.junit:junit-bom` (1) | `5.10.5` / `1.10.5` / `1.10.1` | `EPL-2.0` | Test-Only (`testCompile` / `testRuntime`) | Direct via `spring-boot-starter-test` and `junit-platform-launcher` | Weak copyleft, strictly test-only (never shipped in `bootJar`). | No action required; allowed globally in `config/allowed-licenses.json`. |
| `net.java.dev.jna:jna` | `5.13.0` | `Apache-2.0 OR LGPL-2.1-or-later` | Test-Only (`testCompile` / `testRuntime`) | Transitive via `webdrivermanager` -> `docker-java-transport-httpclient5` | Dual-licensed; `Apache-2.0` option fully resolves LGPL obligations, and dependency is test-only. | Elect `Apache-2.0`. No action required. |

### Informational (Custom Permissive / Non-SPDX License Labels)

| Dependency | Version | Declared License | Scope | Notes |
| --- | --- | --- | --- | --- |
| `org.bouncycastle:bcpkix-jdk18on`, `bcprov-jdk18on`, `bcutil-jdk18on` | `1.76` | `Bouncy Castle Licence` | Test-Only (`webdrivermanager` -> `docker-java`) | Permissive MIT-equivalent license without a standard SPDX ID; allowed in `config/allowed-licenses.json`. |
| `io.gatling:gatling-recorder-bc-shaded` | `1.78.1` | `Bouncy Castle Licence` | Load-Test-Only (`gatling*`) | Same as above. |
| `io.github.metarank:cfor_2.13` | `0.3` | `APL2` (BOM) / `Apache License, Version 2.0` (jk1) | Load-Test-Only (`gatling*`) | Non-SPDX shorthand for Apache-2.0; normalized automatically by `LicenseBundleNormalizer`. |

*Note on JAR-level license scanning differences:* `com.github.jk1.dependency-license-report` inspects both POM metadata and embedded `META-INF/LICENSE*` files, which surfaces secondary/parent license notices inside `jakarta.validation-api` (Apache-2.0), `jakarta.xml.bind-api` (EDL-1.0 / BSD-3-Clause), `jakarta.activation-api` (EDL-1.0 / BSD-3-Clause), and `tomcat-embed-core` (Apache-2.0). All four are permissively licensed in their POMs and CycloneDX SBOM.

---

## Recommended Actions & CI Integration

1. **Automated CI Gate (Implemented):**
   - `config/allowed-licenses.json` defines the approved license allowlist (permissive licenses + `EPL-1.0`/`EPL-2.0`) plus explicit `moduleName`-scoped exceptions for the 4 audited Gatling-only artifacts.
   - `.github/workflows/ci.yml` runs `./gradlew checkLicense cyclonedxBom` on every push/PR and uploads `build/reports/dependency-license` and `build/reports/cyclonedx` as build artifacts.
2. **Local Commands:**
   - Generate JSON and HTML license reports: `./gradlew generateLicenseReport` (outputs to `build/reports/dependency-license/`).
   - Run the CI license compliance check: `./gradlew checkLicense`.
   - Regenerate the CycloneDX 1.6 SBOM: `./gradlew cyclonedxBom` (outputs to `build/reports/cyclonedx/bom.json`; update `sbom.cdx.json` when dependencies change).
3. **Optional Follow-Ups:**
   - If the team wants to eliminate the `javax.jms:javax.jms-api` missing-SBOM-license finding entirely, exclude `io.gatling:gatling-jms` from the `gatling` configuration (the existing Gatling simulations in `src/gatling` only test HTTP/GraphQL).
   - If strict enterprise policy prohibits `EPL-1.0` in production artifacts, replace `spring-boot-starter-logging` (Logback) with `spring-boot-starter-log4j2` (Apache-2.0) and adjust `logstash-logback-encoder` accordingly.
   - Maintain a `THIRD-PARTY-NOTICES` bundle generated from `./gradlew generateLicenseReport` when shipping container images or fat JARs externally.
