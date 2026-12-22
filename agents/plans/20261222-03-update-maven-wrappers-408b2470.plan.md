<!-- 408b2470-56a1-4840-b11e-160fdfd1eedf -->
---
todos:
  - id: "versions"
    content: "Confirm the latest stable Maven and Maven Wrapper releases"
    status: completed
  - id: "openapi"
    content: "Replace the three OpenAPI wrapper scripts and update their wrapper properties"
    status: completed
  - id: "broker"
    content: "Point the broker wrapper at Maven 3.10.3"
    status: completed
  - id: "verify"
    content: "Bootstrap each wrapper from a clean cache and run the project builds and tests"
    status: completed
  - id: "deliver"
    content: "Commit, push the forks and open the pull requests"
    status: completed
isProject: false
---
# Plan: Update Maven wrappers

Date: 2026-12-22
Scope: The Maven wrappers in the three `Calycopis-openapi` codegen projects and the `Calycopis-broker` Java project. No POM, workflow, schema or application changes.
Issue:
 * [uksrc/Calycopis-openapi#45](https://github.com/uksrc/Calycopis-openapi/issues/45) — Update Maven.
 * [uksrc/Calycopis-broker#268](https://github.com/uksrc/Calycopis-broker/issues/268) — Update Maven.
Branch: `20261222-zrq-update-maven` in both repositories.
Result: `Calycopis-broker` commit [`088cf602`](https://github.com/Zarquan/Calycopis-broker-uksrc/commit/088cf6023dc2bda0274cbaea0f187dba42ff0151)
and [PR #270](https://github.com/uksrc/Calycopis-broker/pull/270); `Calycopis-openapi`
commit [`d5eb4dd1`](https://github.com/Zarquan/Calycopis-openapi-uksrc/commit/d5eb4dd104610ab826eeba2f26cd3e2c12a4bd66)
and [PR #46](https://github.com/uksrc/Calycopis-openapi/pull/46).

## Goal

Move every active Maven wrapper off Maven 3.9.9 so workflow failures to download
that distribution cannot recur. The wrappers must use the latest stable Maven
release and the latest Maven Wrapper release.

Success means:

 * every active wrapper downloads and runs Maven 3.10.3 from a clean cache;
 * every wrapper script is the official Maven Wrapper 3.3.4 `only-script` script;
 * all four wrapper properties files name Wrapper 3.3.4 and Maven 3.10.3;
 * the OpenAPI and broker builds continue to pass.

## Version decision

Maven's download page identifies **Maven 3.10.3** as the latest release. The
4.0.0 candidates are not stable releases and are deliberately not used. The
latest Maven Wrapper release and plugin version is **3.3.4**.

## Changes

### Calycopis-openapi

The three active wrappers are:

 * `codegen/java/client/`
 * `codegen/java/spring/`
 * `codegen/python/client/`

In each directory, replace `mvnw` with the `mvnw` from the official
`maven-wrapper-distribution-3.3.4-only-script.zip`, after verifying the
distribution checksum. Set `wrapperVersion=3.3.4` and change `distributionUrl`
to the Maven 3.10.3 binary distribution. Keep `distributionType=only-script`,
the ASF header comments and the existing file layout.

### Calycopis-broker

`java/mvnw` is already the official 3.3.4 script and `wrapperVersion` is already
3.3.4. Change only `distributionUrl` in
`java/.mvn/wrapper/maven-wrapper.properties` to Maven 3.10.3.

Both repositories keep only the tracked `mvnw` and wrapper properties files: no
wrapper JAR, Windows scripts or debug scripts are added. Archived wrappers under
`attic/` and historical notes that mention 3.9.9 are untouched.

## Verification

 * An empty `MAVEN_USER_HOME` in each of the four wrapper directories
   (`./mvnw --version`) downloads and reports Apache Maven 3.10.3.
 * `Calycopis-openapi`: `bin/buildschema.sh`, a clean install of the Java Spring
   and Java client projects, and `bin/buildpythonclient.sh` complete
   successfully. The Python build used a scratch virtualenv for its `build`
   dependency.
 * `Calycopis-broker`: `./mvnw --batch-mode test` passes with 217 tests and
   0 failures.
 * All four `mvnw` files are byte-identical to the official 3.3.4 `only-script`
   script and remain executable.
 * The wrapper diffs contain no whitespace errors, and the pre-existing
   modifications in `notes/zrq/` are not part of the changes.

## Status

status: implemented
details: Implemented in [`088cf602`](https://github.com/Zarquan/Calycopis-broker-uksrc/commit/088cf6023dc2bda0274cbaea0f187dba42ff0151)
  and [PR #270](https://github.com/uksrc/Calycopis-broker/pull/270) for the
  broker, and [`d5eb4dd1`](https://github.com/Zarquan/Calycopis-openapi-uksrc/commit/d5eb4dd104610ab826eeba2f26cd3e2c12a4bd66)
  and [PR #46](https://github.com/uksrc/Calycopis-openapi/pull/46) for the
  OpenAPI wrappers. Both PRs are open. No plan items remain open.

## AIMetrics

```text
AIMetrics: [
    {
    "interval": "2026-12-22T13:19:44/2026-12-22T14:50:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-flash",
    "contribution": {
      "value": 100,
      "units": "%"
      }
    }
  ]
```
