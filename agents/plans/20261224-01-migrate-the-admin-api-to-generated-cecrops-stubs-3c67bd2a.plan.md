<!-- 3c67bd2a-0c6d-4e19-986b-b71a014cb677 -->
---
todos:
  - id: "wiring"
    content: "Add Cecrops version wiring, dependencies, build and CI configuration"
    status: completed
  - id: "java"
    content: "Replace the hand-written admin controllers with the generated AdminApi delegate and services"
    status: completed
  - id: "errors"
    content: "Preserve admin problem-details behaviour for generated validation failures"
    status: completed
  - id: "java-tests"
    content: "Replace the old admin controller and DTO tests with tests for the generated admin API"
    status: completed
  - id: "python-tests"
    content: "Move the Python admin integration tests to the generated Cecrops client"
    status: completed
  - id: "docs"
    content: "Update version, admin API, test and issue documentation"
    status: completed
  - id: "verify"
    content: "Run the Java and Python test suites and review the final diff"
    status: completed
  - id: "deliver"
    content: "Commit, push the branch and record the pull request"
    status: pending
isProject: false
---
# Plan: Migrate the broker admin API to the generated Cecrops Spring interface

Date: 2026-12-24
Scope: `Calycopis-broker` only (Java webapp, build/test wiring, Python integration tests, documentation).
Implements: [issue #252](https://github.com/uksrc/Calycopis-broker/issues/252).
Replaces: [issue #217](https://github.com/uksrc/Calycopis-broker/issues/217).
Branch: `20261224-zrq-admin-openapi`.

## Goal and success criteria

Replace the broker's hand-written `/admin` implementation with the generated Cecrops Spring API, and move the Python integration tests to the generated Python client.

Success means:

- The Java webapp depends on `net.ivoa.calycopis:calycopis-cecrops-spring:1.0.0-SNAPSHOT` and serves all 29 admin operations through the generated `AdminApi`/`AdminApiController`/`AdminApiDelegate`.
- The eleven `Admin*Controller` classes, the seventeen admin `*Request`/`*Response`/`*ResponseFields` classes, and the DTO-bound validation helpers are gone. No hand-written `/admin` mapping remains.
- The admin wire contract follows the Cecrops schema: generated request/response models, `kind`-discriminated `CecropsUpdate` bodies, JSON/YAML server media types, RFC 9457 problem responses, and the existing status/Location behavior.
- `config.yaml` explicitly records the OpenAPI, Cecrops and broker version families, with the Cecrops package versions driving the build and tests.
- Python tests use `calycopis_cecrops_client` for admin operations wherever the generated typed API can express the request. A narrow raw-HTTP path remains for deliberately invalid protocol payloads that the generated client must reject client-side.
- Java tests, the Python integration suite, and CI pass. The PR closes #252 and records #217 as superseded.

## Current state and constraints

- The Cecrops schema defines 13 admin paths and 29 operations. The generated Spring surface is one `AdminApi` interface, one `AdminApiController`, and one `AdminApiDelegate`.
- The Cecrops packages are published in the UKSRC repositories at the versions above. The generated Spring models carry Bean Validation constraints, and the generated API marks request bodies `@Valid`.
- `Calycopis-broker/config.yaml` currently contains only an `openapi` section and a `broker` version. It has no Cecrops version section yet.
- The broker currently has eleven hand-written admin controllers plus admin-only request/response records and validation helpers under `java/src/main/java/net/ivoa/calycopis/broker/spring/webapp`.
- Admin security is already path-based: `/admin/**` requires the `ADMIN` authority. No change is needed.
- The admin update bodies currently have no discriminator. The generated schema requires a `kind` on every update.
- The generated response models use the schema's `NON_EMPTY` inclusion, so unset optional fields may be omitted instead of serialized as `null` (for example an open-ended allocation's `end`). The existing tests often assert literal JSON keys.
- The current broker accepts some inputs more permissively than the schema: upper-case policy kinds, lower-case storage classes, and blank storage classes that fall back to `VOLUME`. The generated stubs and clients enforce the schema's canonical values.
- Issue #4 (change allocation creation to `201`) is still open. This plan preserves the schema's current `303` allocation-create response; #4 remains a separate schema/client change.
- The pre-existing modifications in the two `notes/zrq/` files must be left untouched.

## Design decisions

1. **Generated models are authoritative.** The broker will use generated request and response models directly rather than recreating equivalent DTOs. No schema or codegen changes are made in `Calycopis-cecrops`.
2. **One HTTP adapter, organized domain operations.** Add a generated-delegate implementation plus focused admin operation services. The delegate owns HTTP statuses, `Location` headers, and generated-model mapping; the services own persistence orchestration and validation and reuse the existing entity factories and `BookingTransactionHandler`.
3. **Preserve the existing lifecycle behavior.** Identity, compute/storage pool, allocation and policy create/read/list/update/delete statuses and `Location` targets remain unchanged, except for the schema-driven input changes below. Allocation creation stays `303`.
4. **Error behavior stays under the shared problem-details mechanism.** The existing `ProblemDetailsAdvice`/`ProblemDetailsFactory` and `ProblemType` URIs remain the source of RFC 9457 responses. The shared `IvoaProblemDetails` wire model is field-compatible with the admin schema's `CecropsProblemDetails`; the Python tests will decode admin errors with the Cecrops model to prove compatibility. A second problem-details model is not introduced.
5. **Generated validation needs translation.** Bean Validation fires before the delegate for missing/invalid model fields. Extend the existing advice to map admin request-validation and request-decoding failures by endpoint family to the existing `INVALID_IDENTITY`, `INVALID_POOL`, `INVALID_STORAGE_POOL`, `INVALID_ALLOCATION`, `INVALID_STORAGE_ALLOCATION`, `INVALID_POLICY`, and `INVALID_STORAGE_POLICY` problem types. Explicit service validation remains for cross-field and domain rules.
6. **Typed updates must match their target.** A request carrying a valid `CecropsUpdate` variant for the wrong resource type must be refused with the target endpoint's `400` problem type.
7. **The new schema's stricter input rules are intentional.** Callers must include the update `kind` and use the schema's discriminator and enum spellings. The old case-insensitive policy-kind and lower-case/blank storage-class conveniences are not retained; tests asserting them will become negative tests or be removed. Optional unset response fields may be absent; tests will assert generated-model attributes instead of literal `null` keys.
8. **The generated Java client is not a broker dependency.** The broker uses the generated Spring stubs; the Python client is used by the tests. No new Java client usage is added.
9. **Python controls stay typed where possible.** The existing rules about JSON-only generated clients remain. YAML transport tests belong to the still-open Cecrops issue #2 and are out of scope here.
10. **Cecrops gets its own version section.** Add `cecrops.schema.version`, `cecrops.python.version` and `cecrops.spring.version` to the broker config, following the existing OpenAPI pattern. These are broker-side pins, not values copied automatically from the Cecrops repository. The schema version is compatibility metadata; only the Spring and Python package versions are consumed by the broker build and test client installation. Do not add a Cecrops schema path or generated-schema filename, because the broker does not process that schema.

## Implementation

### 1. Build, versions, and dependency wiring

Update `config.yaml` with a Cecrops section alongside `openapi` and `broker`:

```yaml
openapi:
  schema:
    version: "1.0.11"
  python:
    version: "1.0.11.dev0"
  spring:
    version: "1.0.11-SNAPSHOT"

cecrops:
  schema:
    version: "1.0.0"
  python:
    version: "1.0.0.dev0"
  spring:
    version: "1.0.0-SNAPSHOT"

broker:
  version: "1.0.12-SNAPSHOT"
```

The new values mirror the versions published by `Calycopis-cecrops`. They are explicit pins: a Cecrops release is not picked up by the broker until this section is updated and the broker is rebuilt.

- Extend `bin/versions.sh` to read `.cecrops.schema.version`, `.cecrops.python.version` and `.cecrops.spring.version`, export `CALYCOPIS_CECROPS_SCHEMA_VERSION`, `CALYCOPIS_CECROPS_PYTHON_VERSION` and `CALYCOPIS_CECROPS_SPRING_VERSION`, and write them to `GITHUB_ENV`.
- Add the `calycopis-cecrops-spring` dependency to `java/pom.xml`, using `CALYCOPIS_CECROPS_SPRING_VERSION`. The existing UKSRC Nexus repository entries should resolve it.
- Add `calycopis_cecrops_client == ${CALYCOPIS_CECROPS_PYTHON_VERSION}` to `tests/python/requirements.txt`.
- Add the new version variables to the CI environment and diagnostics in `.github/workflows/build-packages.yml`, and to the retained test-container build arguments/build scripts. `CALYCOPIS_CECROPS_SCHEMA_VERSION` is reported for compatibility but is not consumed by Maven.
- Add `CECROPS_CODE` to `calycopis.env`, the documented container path table, and the development setup guidance.
- Keep the broker, OpenAPI and Cecrops version families independent. The broker revision remains a product version; the OpenAPI package versions pin the ExecutionBroker contract; the Cecrops package versions pin the admin contract. Document the resulting compatibility mapping in the version-management documentation.

### 2. Java webapp

- Add a new package `net.ivoa.calycopis.broker.spring.webapp.admin` containing:
  - `AdminApiDelegateImpl`, a Spring service implementing the generated `AdminApiDelegate`. It implements all 29 operations explicitly and does not rely on the generated default methods. It implements the generated interface directly rather than extending `BaseDelegateImpl`, because the admin operations do not use caller identity or request example data.
  - Focused operation services: `AdminIdentityService`, `ComputePoolAdminService`, `ComputeAllocationAdminService`, `ComputePolicyAdminService`, `StoragePoolAdminService`, `StorageAllocationAdminService`, and `StoragePolicyAdminService`.
  - An `AdminResponseMapper` for entity-to-generated-model conversion, including selecting the correct concrete `Cecrops*Policy` response subclass for policy lists and selects.
- Move the existing controller logic into these services. Reuse the existing `Simple*ResourcePoolEntityFactory`, allocation and policy factories, and `BookingTransactionHandler`; preserve their transaction, over-commit, reservation and locking behavior. Port the old cross-field allocation and policy validation rules into the services and reuse the existing engine policy validators.
- Map generated request types to domain operations, including:
  - identity creation from `CecropsIdentityCreate`;
  - pool/allocation/policy creation from the generated create models;
  - update variants from the generated `CecropsUpdate` subtypes, with target-type checking;
  - policy-kind dispatch to the existing simple policy kinds.
- Have the delegate return `201` with the appropriate `Location` for pool and policy creation, `201` without a `Location` for identity creation, `303` with `Location` for allocation creation, `204` for deletes, and `200` for selects, lists and updates. For allocation creation the generated delegate signature uses `CecropsProblemDetails` because that is how the schema's default error response is generated; return a header-only `303` response of that generic type and do not change the status contract.
- Rely on the existing `net.ivoa.calycopis` component scan to pick up the generated `AdminApiController`. The generated controller uses the same `/admin/...` paths and the existing security rules continue to apply.
- Remove, in the same change:
  - all eleven `Admin*Controller` classes;
  - all admin-only request/response/field-interface classes (the 17 classes identified above);
  - the four record-bound admin validation helpers, after their rules are moved into the new services.
- Do not leave old and generated `/admin` mappings active together; doing so would cause duplicate request mappings.
- Preserve the existing log messages where they describe admin actions.

### 3. Error and validation handling

- Add admin-aware handling to the existing problem-details advice for request validation and request-body decoding failures, mapping by admin endpoint family to the existing problem type and keeping the original field information in the detail.
- Continue throwing `BrokerProblemException` with the existing problem types for business errors: duplicate names, unknown identifiers, invalid windows, over-commit conflicts, and similar rules.
- Keep the response content type `application/problem+json` and the current `instance` behavior.
- Add tests proving that pre-delegate generated validation still produces the existing identity/pool/allocation/policy problem-type URIs and that non-admin execution-broker error behavior is unchanged.

### 4. Python integration tests

- Add a shared authenticated admin-client fixture (and the ability to create an unauthenticated or non-admin client) using `CecropsAdminClient`, configured from the existing broker URL and admin credentials.
- Update `tests/python/conftest.py` so identity seeding and pool cleanup use the generated client instead of raw admin HTTP.
- Convert all Python modules that currently use admin HTTP to the generated client. This includes the six `any/test_admin_*.py` modules, `test_problem_details.py`, `test_actuator_metrics.py`, and the state tests that create/read/update admin resources during setup. Replace old literal-payload helpers with generated request models and assert on generated response attributes.
- Use the generated client's `*_with_http_info` calls where tests must inspect a `Location` header. Use the `CecropsAdminClient` allocation helpers where tests need the `303` redirect followed; retain a low-level protocol assertion for the allocation redirect status and target.
- Catch `ApiException` subclasses for expected `400`/`401`/`403`/`404`/`409` responses and assert their status and body. Decode admin problem bodies with `CecropsProblemDetails` where the test checks the error contract.
- Retain a small, clearly named raw-HTTP helper only for tests that deliberately send requests the generated client cannot construct: missing required fields, blank or malformed values, non-canonical enum/discriminator values, malformed UUIDs, unsupported media types, and similar protocol-level cases. Normal setup, success and domain-error paths must use the generated client.
- Update tests affected by the schema changes:
  - update bodies must carry the correct `kind`;
  - previous case-insensitive policy-kind and lower-case/blank storage-class acceptance tests become `400` tests or are removed;
  - assertions that look for explicit `"end": null` or other unset optional JSON keys become assertions on generated-model attributes;
  - policy responses are asserted as the generated concrete policy types and lists as the generated policy base/list response.
- Keep the existing coverage for authentication and ADMIN authorization, duplicate-name conflicts, malformed identifiers, invalid allocation sizes/windows, over-commit `409`, deletion constraints, and provisional storage/booking state behavior.
- Add at least one client-level test that proves admin error bodies decode as `CecropsProblemDetails` and that generated update models round-trip through the server with their `kind`.

### 5. Java tests

- Replace `AdminIdentityControllerTest` with a test that drives the generated `AdminApiController` and the broker's delegate/services, with validation and the problem-details advice active. Keep the existing 400/409/201 identity assertions, adapt them to generated request models, and add a missing-field validation test.
- Remove `PoolAdminShapeTest`, which tests the deleted hand-written DTO records. Replace its useful field-preservation checks with tests for the new response mapper or generated-model responses.
- Add delegate-level tests for representative status codes, `Location` headers, allocation `303`, wrong update-kind rejection, and policy subtype responses.
- Add a reflection guard that every operation method declared by the generated `AdminApiDelegate` is implemented by the broker delegate, so a generated default `501` cannot silently replace an operation.
- Add tests for the admin validation-to-problem-type mapping. Keep the full Java test suite green.

### 6. Documentation and issue handling

- Update `AGENTS.md`, `README.md`, and the admin section of `docs/deployment.md` to describe the Cecrops admin schema, the generated Spring stubs, the new client dependency, the required update `kind`, and the current status/response rules.
- In the version-management documentation, list the three version families and their compatibility relationship, including the Cecrops package versions and the fact that they are explicit build pins.
- Update stale references to the removed controller classes and to the old DTO test names, including in `docs/rfc9457-error-responses.md`.
- Document the intentional contract changes and the follow-up issues (#4 for `201` allocation creation and #2 for YAML transport tests).
- In the PR body, state that the work implements #252 and supersedes #217.

## Verification and acceptance checks

- Resolve `calycopis-cecrops-spring:1.0.0-SNAPSHOT` from the configured Maven repository.
- Run `source bin/versions.sh config.yaml` and confirm all OpenAPI, Cecrops and broker variables are exported and written to `GITHUB_ENV` when available.
- Run the Java Maven test suite; all Java tests pass.
- Run the Python integration suites through the existing test runner after installing the new requirements; the admin suites, problem-details tests, metrics tests and affected state tests pass.
- Run the existing CI workflow end to end, including the new version diagnostics and test-image arguments.
- Confirm no hand-written admin controller, request, response or field-interface classes remain, and no generated delegate operation falls through to the default implementation.
- Confirm `/admin/**` still requires ADMIN, all 29 operations work, update bodies require and honor `kind`, JSON and problem+json responses are correct, allocation creation remains `303`, and other resource creates remain `201`.
- Confirm execution-broker endpoints, persistence and security rules are unchanged outside the admin surface.
- Confirm the broker config's Cecrops values remain explicit pins and are not silently inherited from another repository.

## Out of scope

- Changing allocation creation from `303` to `201` (issue #4).
- Curl/YAML transport tests (issue #2) and YAML support in the generated Python client.
- Any schema, codegen or package changes in `Calycopis-cecrops`.
- Using the generated Java client as a broker runtime dependency.
- Preserving the old permissive case-insensitive admin input behavior.
- Changes to the ExecutionBroker API, database schema, offer semantics or entity persistence.
- Closing #217 by implementing unrelated offer-pool exposure; it is recorded as superseded by #252 as directed.
- Automatic synchronization of the broker's Cecrops version pins with the Cecrops project.

## Risks and assumptions

- Handling generated validation before the delegate is the main correctness risk; it must preserve existing problem-type behavior without changing execution API errors.
- The generated `AdminApiDelegate` defaults return `501`, so missing overrides can look like a runtime failure rather than a compile error; the reflection guard and integration tests address this.
- Some Python tests currently encode the old wire quirks (`kind`-less updates, explicit nulls, permissive casing). These must be updated deliberately rather than weakened.
- The test client and Spring artifacts are currently published at the chosen versions. If either is unavailable when work starts, republishing from `Calycopis-cecrops` is a prerequisite, not a broker-side workaround.
- The existing uncommitted modifications in the two `notes/zrq/` files are unrelated and must not be staged or changed.

## Verification

- `source bin/versions.sh config.yaml` exported the broker, OpenAPI and Cecrops
  variables, and wrote them to `GITHUB_ENV` when a file was supplied.
- Java: `MAVEN_USER_HOME=/Calycopis/agents/scratch/m2 ./mvnw --batch-mode
  -Dmaven.repo.local=/Calycopis/agents/scratch/m2/repository test` passed with
  230 tests, 0 failures, 0 errors and 0 skipped.
- Python: 123 tests passed across the six `tests/python/any/test_admin_*.py`
  modules, `test_actuator_metrics.py` and `test_problem_details.py`, against a
  docker-profile broker run from the built JAR in the test pod.
- Python state modules changed by this work: 15 passed, 6 skipped against the
  same docker-profile broker. A run of the whole `states` directory under the
  docker profile also reached the unchanged mock-platform-only
  `test_storage_reservation_pool_mock.py`, which requires the mock profile and
  failed for that reason; the CI runner excludes the states suite.
- Python static checks: `python -m compileall -q tests/python`, `pyflakes` on all
  changed test modules and the conftest, and `pytest --collect-only` passed
  (196 tests collected).
- Configuration checks: `config.yaml`, the build workflow, the changed shell
  scripts, and every added `AIMetrics` JSON block were validated.
- The full GitHub Actions workflow and the OCI image build were not run. The
  image build cannot run inside this agent container because of the Podman socket
  binding limitation documented in `AGENTS.md`; the integration tests were run
  against the built JAR in a source-run broker container instead.
- The deliver todo (commit, push and pull request) remains pending explicit
  approval of the change set and commit message.

## Status

status: in-progress

## AIMetrics

```text
AIMetrics: [
    {
    "timestamp": "2026-12-24T06:50:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-flash",
    "contribution": {
      "value": 100,
      "units": "%"
      }
    },
    {
    "interval": "2026-12-24T06:52:00/2026-12-24T07:40:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-flash",
    "contribution": {
      "value": 10,
      "units": "%"
      }
    }
  ]
```
