<!-- 66d652b6-b0a3-4c1c-9581-52eb3a0824e0 -->
---
todos:
  - id: "pins"
    content: "Bump the broker to the renamed adminapi packages and update its version pins"
    status: completed
  - id: "java"
    content: "Update the Java admin web layer and its tests for the adminapi packages and Admin-prefixed models"
    status: completed
  - id: "python"
    content: "Update the Python tests, requirements and client helper for the adminapi module and models"
    status: completed
  - id: "config-ci"
    content: "Rename the broker config key, version variables, Docker arguments and CI references"
    status: completed
  - id: "docs"
    content: "Update live documentation, repository links and checkout paths while retaining CECROPS_CODE, CECROPS_REPO and CECROPS_HOME and the historical references"
    status: completed
  - id: "verify"
    content: "Build and run the broker and its Python test suites against the adminapi packages"
    status: pending
  - id: "deliver"
    content: "Commit, push the branch and open the pull request"
    status: pending
isProject: false
---
# Plan: Update broker for the Calycopis-adminapi packages

Date: 2026-12-27
Scope: `Calycopis-broker` — adopt the renamed `Calycopis-adminapi` Java artifacts, Python client, config keys, build variables and live references. No public API, admin API, database, wire or behaviour changes.
Parent: [Calycopis-adminapi rename plan](https://github.com/uksrc/Calycopis-adminapi/blob/main/agents/plans/20261227-01-rename-the-admin-api-project-to-calycopis-adminapi-b0e6f124.plan.md) — merged as [PR #6](https://github.com/uksrc/Calycopis-adminapi/pull/6).
Branch: `20261227-zrq-adminapi-packages`.

## Goal

Move the broker to the renamed admin API packages and remove the old project name from its live configuration, scripts, tests and documentation.

Success means:

 * the broker builds against `net.ivoa.calycopis:calycopis-adminapi-spring`, and its Java code imports `net.ivoa.calycopis.adminapi.*` and the `Admin*` model classes;
 * the Python tests install and import `calycopis_adminapi_client`, use the `Admin*` models and the `AdminClient` wrapper;
 * `config.yaml` uses an `adminapi` section, and the broker's scripts, POM and workflow use `CALYCOPIS_ADMINAPI_*`;
 * live references name `Calycopis-adminapi`, the new fork and the `/Calycopis/Calycopis-adminapi` path, while `CECROPS_CODE`, `CECROPS_REPO` and `CECROPS_HOME` keep their names;
 * the public ExecutionBroker API, the admin API paths and wire payloads, the database schema and the `kind` discriminator values are unchanged;
 * the Java and Python test suites pass against the new packages.

## Context

 * The rename merged in `Calycopis-adminapi` as [PR #6](https://github.com/uksrc/Calycopis-adminapi/pull/6) and the new packages were published to the UKSRC Nexus. This plan is now unblocked.
 * The admin API is specific to the Calycopis-broker implementation, unlike the IVOA standard API in `Calycopis-openapi`. The public API packages and imports are not changed.
 * The current pins in `config.yaml` are schema `1.0.0`, Python `1.0.0.dev0` and Spring `1.0.0-SNAPSHOT`. The new coordinates use those versions.
 * Twelve Java files under `java/src` (nine main admin classes and three admin test classes) and sixteen Python test modules under `tests/python` reference the old packages or `Cecrops*` names. `tests/python/requirements.txt`, `tests/python/Dockerfile` and the deprecated `tests/python/bin/build-tests.sh` also use the old package and variable names.
 * `java/pom.xml`, `.github/workflows/build-packages.yml`, `bin/versions.sh`, `config.yaml`, `calycopis.env`, `docs/deployment.md`, `AGENTS.md` and `README.md` contain live references.
 * The container's `CECROPS_CODE` environment variable now has the value `/Calycopis/Calycopis-adminapi`, but the broker's `calycopis.env` mirror still contains the old path. The `CECROPS_CODE`, `CECROPS_REPO` and `CECROPS_HOME` names are retained by request; their values follow the renamed repository and checkout path.
 * Historical references in `agents/plans/` and `notes/` stay unchanged. The demo is out of scope and is being moved to a separate repository.

## Changes

### Dependencies, configuration and CI

 * `config.yaml` — rename the `cecrops` section to `adminapi` and set its versions to the published adminapi versions. Leave `openapi`, `broker` and the broker version unchanged.
 * `bin/versions.sh` — read `.adminapi.*`; rename the exported variables to `CALYCOPIS_ADMINAPI_SCHEMA_VERSION`, `CALYCOPIS_ADMINAPI_SPRING_VERSION` and `CALYCOPIS_ADMINAPI_PYTHON_VERSION`; update the `GITHUB_ENV` writes.
 * `java/pom.xml` — change the dependency artifactId to `calycopis-adminapi-spring`, use `${env.CALYCOPIS_ADMINAPI_SPRING_VERSION}`, and update the comment link to the renamed project.
 * `.github/workflows/build-packages.yml` — replace every `CALYCOPIS_CECROPS_*` echo and environment reference with `CALYCOPIS_ADMINAPI_*`.
 * `calycopis.env` — keep `CECROPS_CODE` and set its value to `/Calycopis/Calycopis-adminapi`.
 * `tests/python/requirements.txt` — pin `calycopis_adminapi_client == ${CALYCOPIS_ADMINAPI_PYTHON_VERSION}`.
 * `tests/python/Dockerfile` — rename the `CALYCOPIS_CECROPS_*` build arguments and environment variables.
 * `tests/python/bin/build-tests.sh` — rename its `CALYCOPIS_CECROPS_*` references, even though the script is marked deprecated.

### Java

 * Update the nine main admin classes under `java/src/main/java/net/ivoa/calycopis/broker/spring/webapp/admin/` and the three admin test classes under `java/src/test/java/net/ivoa/calycopis/broker/spring/webapp/admin/` to import `net.ivoa.calycopis.adminapi.*` and use the `Admin*` model classes.
 * The generated API and delegate names and the method signatures are otherwise unchanged; no endpoint, mapping, persistence or response logic changes.
 * Keep the public ExecutionBroker API code and its `Calycopis-openapi` imports untouched.

### Python tests

 * Update the sixteen Python modules under `tests/python` that reference the old package or model names, including `conftest.py`, the admin tests under `any/`, the problem-details and actuator tests, and the `states/` tests. Import `calycopis_adminapi_client`, use the `Admin*` models and the `AdminClient` wrapper, and rename local aliases such as `CecropsApiException` and `CecropsConflictException` to their `Admin` equivalents.
 * Do not change test behaviour or the expected wire payloads.

### Documentation

 * `AGENTS.md` — update the environment-variable table's value and description for `CECROPS_CODE` (keeping the name), the admin API references, generated class names, version references and live repository links.
 * `README.md` and `docs/deployment.md` — update the live project links and the admin client package and model names. In the deployment snippet, update the admin repository URL and checkout paths, keeping the `CECROPS_REPO`, `CECROPS_HOME` and `CECROPS_CODE` names. The maintainer's host `${HOME}/calycopis.env` needs the same path edits.
 * Update the `AIMetrics` blocks of modified files and the copyright year per the repository rules.
 * Do not edit the historical `agents/plans/*` or `notes/*` files.

## Verification

 * Confirm the adminapi packages are published and resolve at the pinned versions.
 * Build the broker:

   ```bash
   source bin/versions.sh config.yaml
   pushd java
   ./mvnw clean test
   popd
   ```

 * Run the Python test suites (`any`, `mock`, `docker`, `states`) using the sequence documented in `AGENTS.md`; all suites must pass against the adminapi client, with the same results as before the rename.
 * Confirm the admin API paths, field names, media types, `kind` values and response semantics are unchanged; the broker's public API tests and state tests must pass unchanged.
 * Search live files for `cecrops` and `Cecrops`; the only remaining occurrences should be the retained `CECROPS_CODE`, `CECROPS_REPO` and `CECROPS_HOME` names, the historical files under `agents/plans/` and `notes/`, and this plan. The retained `CECROPS_CODE` value must be `/Calycopis/Calycopis-adminapi`.

## Out of scope

 * The adminapi rename itself: see the parent plan in `Calycopis-adminapi`.
 * The public `Calycopis-openapi` API and the IVOA standard work.
 * The demo, which is being moved to a separate repository.
 * The historical plans and notes, and renaming `CECROPS_CODE`, `CECROPS_REPO` or `CECROPS_HOME`.

## Status

status: implemented
details: Implemented in [`2b32cb9b`](https://github.com/Zarquan/Calycopis-broker-uksrc/commit/2b32cb9bc30c78aaaec4ea5b7a2bfdc9377b1489) and opened as [PR #275](https://github.com/uksrc/Calycopis-broker/pull/275). Java tests (230) and Python `any`/`mock` suites (225) pass. The `states` suite result matches `main` (10 passed, 9 failed, 9 skipped); those failures are pre-existing and tracked in #274. The docker suite was not run.

## AIMetrics

```text
AIMetrics: [
    {
    "timestamp": "2026-12-27T05:53:38",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-flash",
    "contribution": {
      "value": 100,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-27T06:04:29",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-flash",
    "contribution": {
      "value": 4,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-27T07:14:39",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-flash",
    "contribution": {
      "value": 8,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-27T07:37:25",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-flash",
    "contribution": {
      "value": 2,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-27T07:41:10",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-flash",
    "contribution": {
      "value": 2,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-27T07:43:26",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-flash",
    "contribution": {
      "value": 4,
      "units": "%"
      }
    }
  ]
```
