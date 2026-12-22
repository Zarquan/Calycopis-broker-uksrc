<!-- 29511d99-fe04-4f3d-81e8-7e15bda65db0 -->
---
todos:
  - id: "branch"
    content: "Create the feature branches in Calycopis-openapi and Calycopis-broker"
    status: completed
  - id: "openapi-schema"
    content: "Document /direct 400 as ProblemDetails only and bump the schema versions"
    status: completed
  - id: "openapi-build"
    content: "Build the merged schema, Spring package and Python client; verify the generated 400 mapping"
    status: completed
  - id: "broker-code"
    content: "Remove ErrorResponseSettings and make /direct always throw execution-rejected"
    status: completed
  - id: "admin-identity"
    content: "Convert the admin identity 400/409 errors to BrokerProblemException and add the new problem types"
    status: completed
  - id: "java-tests"
    content: "Update the Java tests for direct execution and admin identity problem details"
    status: completed
  - id: "python-tests"
    content: "Update the Python direct test and add admin identity problem tests"
    status: completed
  - id: "docs"
    content: "Update AGENTS.md, the RFC 9457 report and both version files"
    status: completed
  - id: "verify-java"
    content: "Run the Java test suite and fix failures"
    status: completed
  - id: "verify-python"
    content: "Run the Python any/mock suites against a mock broker and fix failures"
    status: completed
  - id: "commit"
    content: "Review the diff, commit with the project tooling and prepare the pull requests"
    status: completed
isProject: true
---
# Plan: Simplify error responses

Date: 2026-12-22
Scope: `Calycopis-openapi` schema and versions, and `Calycopis-broker` web error handling, tests and documentation. No database, JPA, engine or success-response changes.
Issue:
 * [uksrc/Calycopis-broker#250](https://github.com/uksrc/Calycopis-broker/issues/250) — Simplify `/direct` error responses.
Builds on:
 * [uksrc/Calycopis-broker#90](https://github.com/uksrc/Calycopis-broker/issues/90) — RFC 9457 evaluation.
 * [uksrc/Calycopis-openapi#38](https://github.com/uksrc/Calycopis-openapi/pull/38) — schema support for `ProblemDetails`.
 * [uksrc/Calycopis-broker#185](https://github.com/uksrc/Calycopis-broker/pull/185) — broker RFC 9457 implementation.

## Goal

Make the broker's HTTP error contract uniform: every error response from every
broker endpoint, including `POST /direct`, is an RFC 9457
`application/problem+json` document. Remove the
`calycopis.broker.errors.direct-execution-problem-details` flag and the
`ErrorResponseSettings` binding behind it.

Success means:

 * no code, configuration or current documentation refers to the flag or
   `ErrorResponseSettings`;
 * a rejected `POST /direct` always returns `400 application/problem+json`
   with `type=urn:ivoa:calycopis:error:execution-rejected`, `status=400`,
   `instance=/direct`, a `detail` from the failed session's first message and
   the failed session's messages in the `messages` extension member;
 * a successful `POST /direct` still returns `303` with `Location`, or `200`;
 * every other API error path returns a problem document, including `400`,
   `401`, `403`, `404`, `409`, `500`, malformed bodies, unknown paths, wrong
   methods and unsupported media types;
 * `POST /admin/identities` returns problem documents for its `400` and `409`
   paths, while its `201` success response is unchanged;
 * the OpenAPI schema documents the `/direct` `400` as `ProblemDetails` only,
   and the generated clients no longer map that status to
   `AbstractExecutionSession`;
 * the Java tests, the Python `any` and `mock` suites, and the schema/client
   builds pass.

## Current state

 * `DirectApiDelegateImpl` checks
   `errorResponseSettings.isDirectExecutionProblemDetails()`; the default
   returns the old `400` with an `IvoaAbstractExecutionSession` body.
 * `ErrorResponseSettings` and `ErrorResponseSettingsImpl` exist only for this
   flag, bound from `calycopis.broker.errors` in `application.yaml`.
 * The four OpenAPI schema paths already use `ProblemDetails` for their
   explicit `400`/`403`/`404` and `default` responses, except the `/direct`
   `400`, which still advertises `AbstractExecutionSession` for JSON, XML and
   YAML alongside `application/problem+json`.
 * All admin controllers except `AdminIdentityController` already throw
   `BrokerProblemException`. `AdminIdentityController` is the only endpoint
   returning ad-hoc `Map` error bodies with `400` or `409`.
 * Spring Security `401`/`403`, the `ProblemDetailsAdvice` framework handlers
   and the unknown-path path already produce problem documents.
   `ProblemDetailsAdvice`, `ProblemDetailsFactory` and `ProblemDetailsWriter`
   need no structural change.
 * The versions are currently `1.0.9`, `1.0.9-SNAPSHOT` and `1.0.9.dev0` in
   both projects.

## Decisions

 * A rejected direct execution is treated as a protocol error, not a domain
   result. The failed session body is not duplicated as an extension member;
   its diagnostics move to `messages`.
 * The existing `ProblemType.EXECUTION_REJECTED`
   (`urn:ivoa:calycopis:error:execution-rejected`, `400`) is the type for direct
   rejections.
 * Two broker-only problem types are added for the admin identity endpoint:
   `urn:ivoa:calycopis:error:invalid-identity` (`400`) and
   `urn:ivoa:calycopis:error:identity-name-in-use` (`409`). The admin endpoint
   is not in the OpenAPI schema, so no schema change is needed for these.
 * The duplicate-identity response no longer echoes the existing identity UUID.
   The test helper `_seed_user` is updated to handle a `409` problem body
   without reading `uuid`.
 * Errors remain strictly `application/problem+json`, even when the request's
   `Accept` is XML or YAML.
 * Versions move to `1.0.10`, `1.0.10-SNAPSHOT` and `1.0.10.dev0`, following
   the project's patch-bump convention.
 * Actuator endpoints and container-level error pages are framework-owned and
   out of scope.
 * No database, JPA or engine changes, and no new dependencies.

## Changes

### Calycopis-openapi

 * `schema/v1.0/execution-broker.yaml`
   * Replace the `/direct` `400` description with the RFC 9457
     `execution-rejected` description.
   * Remove the `application/json`, `application/xml` and `application/yaml`
     content entries from that response, leaving only
     `application/problem+json` with `ProblemDetails`.
   * Add the `execution-rejected` type to the `ProblemDetails` examples in
     `schema/v1.0/components.yaml`.
 * `config.yaml`: set the schema, Spring and Python versions to `1.0.10`.
 * `AGENTS.md`: document the `/direct` `400` problem response, state that
   errors are `application/problem+json`, and refresh the stale `1.0.7`
   version references.
 * Build the merged schema, the Spring package and the Python client, and
   verify that the generated direct `400` maps to `ProblemDetails`.

### Calycopis-broker Java

 * Delete `ErrorResponseSettings` and `ErrorResponseSettingsImpl`.
 * Remove the `calycopis.broker.errors` block from `application.yaml`.
 * `DirectApiDelegateImpl`
   * Remove the settings import, field and constructor parameter.
   * On the failed-session branch, always build the messages list, derive the
     detail from the first non-blank message (fallback
     `"The execution request was rejected."`) and throw
     `BrokerProblemException(ProblemType.EXECUTION_REJECTED, detail, messages)`.
   * Remove the old `ResponseEntity` `400` fallback.
 * `AdminIdentityController`
   * Throw `BrokerProblemException` with `INVALID_IDENTITY` for a missing
     username or password.
   * Throw `BrokerProblemException` with `IDENTITY_NAME_IN_USE` for a
     duplicate username.
   * Keep the `201` success body unchanged.
 * `ProblemType`
   * Add `INVALID_IDENTITY` (`400`, `invalid-identity`,
     `Invalid identity request`).
   * Add `IDENTITY_NAME_IN_USE` (`409`, `identity-name-in-use`,
     `Identity name already in use`).
 * Append an `AIMetrics` entry to every modified authored file.

### Tests

 * Delete `ErrorResponseSettingsImplTest`.
 * Rewrite `DirectApiDelegateImplTest` to assert the unconditional
   `BrokerProblemException`, including the fallback detail for a failed
   session with no messages.
 * Extend `ProblemDetailsAdviceTest` with an `execution-rejected` endpoint and
   assertions for the `400` problem document and `messages` extension.
 * Add `AdminIdentityControllerTest` with standalone MockMvc and mocked
   identity dependencies, covering missing username, missing password,
   duplicate username and the `201` success response.
 * Rewrite `tests/python/mock/test_direct_problem_details.py` to assert the
   `execution-rejected` problem response.
 * Extend `tests/python/any/test_problem_details.py` with the identity `400`
   and `409` problem cases.
 * Update `tests/python/conftest.py` so `_seed_user` handles a `409` problem
   body without expecting a `uuid`.

### Documentation

 * `AGENTS.md`: update the `/direct` API surface, the media-types note, the
   admin identity note, the Python test table and the version references.
 * `docs/rfc9457-error-responses.md`: add a dated follow-up note and update
   the present-tense flag statements in the summary, sections 5.3, 5.4, 5.5,
   5.9, 6.2, 6.3, 8, 9, 10 and 11. Keep the historical evaluation record.
 * `config.yaml` in both projects: bump to `1.0.10`.

## Public API and schema impact

 * `/direct` `400` changes from an `AbstractExecutionSession` body to
   `application/problem+json` `ProblemDetails`. This is a breaking change for
   clients that parsed the old body; the diagnostics remain in `messages`.
 * The generated Python client's `direct_execution` `400` return type changes
   from `AbstractExecutionSession` to `ProblemDetails`. The hand-written
   `ExecutionBrokerClient.direct_execute` still treats non-`200`/`303` as
   unexpected, which is unchanged behaviour.
 * `POST /admin/identities` `400`/`409` bodies change from ad-hoc maps to
   `ProblemDetails`; the `201` body is unchanged.
 * The Spring context loses the `ErrorResponseSettings` bean; the direct
   delegate no longer depends on it.

## Edge cases

 * A failed direct session with no messages or a blank first message uses the
   fallback detail and omits `messages`.
 * A failed direct session with messages uses the first message as `detail`
   and the full list as `messages`.
 * Successful direct execution is unchanged.
 * Missing identity fields produce distinct `invalid-identity` details.
 * A duplicate identity produces `identity-name-in-use` without the existing
   UUID.
 * Malformed bodies, unknown paths, wrong methods, unsupported media types and
   unexpected exceptions still produce problem documents through the existing
   advice.
 * Security `401`/`403` still produce problem documents and preserve
   `WWW-Authenticate`.
 * The Docker connector `404` and the unknown path `404` are unchanged.
 * Actuator and container error pages are out of scope.

## Verification

 1. `grep -rn "direct-execution-problem-details\|ErrorResponseSettings"` over
    both projects returns no code, configuration or current-documentation
    hits.
 2. Build the OpenAPI schema, Spring package and Python client; inspect the
    merged `/direct` `400` and the generated `400` response map.
 3. Run the Java tests with `./mvnw clean test` after `source
    bin/versions.sh config.yaml`.
 4. Start a mock-profile broker with PostgreSQL, install the new Python client
    wheel and run `pytest -v tests/python/any
    tests/python/mock` plus the targeted problem-details and identity tests.
 5. Run `git diff --check`, confirm only intended files are staged, leave the
    pre-existing `notes/zrq/` changes unstaged, and check the copyright year
    and `AIMetrics` entries.
 6. Commit with `bin/agent-commit`, open the openapi pull request first, then
    the broker pull request.

## Out of scope

 * Actuator endpoints and container-level error pages.
 * Success-response media types or content negotiation.
 * Turning `result: NO` offer sets into HTTP errors.
 * Refactoring the existing `ProblemDetails*` classes or security handlers.
 * Database, JPA or engine changes.
 * Python client wrapper API changes.
 * The unrelated `notes/zrq/` working-tree changes.

## Status

status: implemented
details: Implemented in commit [`763019d2`](https://github.com/uksrc/Calycopis-broker/commit/763019d2)
  and merged as [PR #267](https://github.com/uksrc/Calycopis-broker/pull/267) at `e12be692`.
  The schema change is [uksrc/Calycopis-openapi#44](https://github.com/uksrc/Calycopis-openapi/pull/44),
  merged at `ce083f6f`. The Java suite passes with 217 tests, and the Python
  any/mock suites pass with 226 tests. No plan items remain open.

## AIMetrics

```text
AIMetrics: [
    {
    "timestamp": "2026-12-22T11:10:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 100,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-22T11:28:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 5,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-22T12:20:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 2,
      "units": "%"
      }
    }
  ]
```
