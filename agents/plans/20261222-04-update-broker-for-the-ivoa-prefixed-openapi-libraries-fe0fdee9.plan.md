<!-- fe0fdee9-b3d5-42c3-a793-6f5137624201 -->
---
todos:
  - id: "versions"
    content: "Bump the broker's OpenAPI library and broker versions to 1.0.11"
    status: completed
  - id: "java"
    content: "Update the Java data-resource code for the renamed generated Spring classes"
    status: completed
  - id: "python-tests"
    content: "Update the Python integration tests for the renamed generated client models"
    status: completed
  - id: "python-demo"
    content: "Update the demo client scripts and snippets for the renamed generated models"
    status: completed
  - id: "docs"
    content: "Refresh current documentation references to the generated model classes"
    status: completed
  - id: "verify"
    content: "Build the broker and run the Java and Python test suites against the 1.0.11 libraries"
    status: completed
  - id: "deliver"
    content: "Commit, push the fork branch and open the pull request"
    status: completed
isProject: false
---
# Plan: Update broker for the Ivoa-prefixed OpenAPI libraries

Date: 2026-12-22
Scope: `Calycopis-broker` — compile and test the broker, integration tests and demo client against the OpenAPI 1.0.11 libraries. No API, database or broker behaviour changes.
Issue: [uksrc/Calycopis-broker#251](https://github.com/uksrc/Calycopis-broker/issues/251) — update the broker for the new OpenAPI libraries.
Branch: `20261222-zrq-ivoa-prefix`.
Result: [`7dae8930`](https://github.com/Zarquan/Calycopis-broker-uksrc/commit/7dae893045f5d6e883f82bebf13e4b3fc131172e) and [PR #271](https://github.com/uksrc/Calycopis-broker/pull/271).

## Goal

Move the broker from the OpenAPI 1.0.10 packages to the 1.0.11 packages produced after the `Ivoa` prefix moved into the schema.

Success means:

 * the broker builds against `calycopis-openapi-spring:1.0.11-SNAPSHOT`;
 * the Java data-resource code uses the renamed generated model classes;
 * the Python integration tests and demo client use the renamed generated models;
 * the Python wrapper API is unchanged;
 * the wire API, persisted data and discriminator `kind` values are unchanged;
 * the broker and its test suites pass against the 1.0.11 libraries.

## Context

* [uksrc/Calycopis-openapi#42](https://github.com/uksrc/Calycopis-openapi/issues/42) moved the `Ivoa` prefix into the schema and merged as [PR #47](https://github.com/uksrc/Calycopis-openapi/pull/47).
* The OpenAPI 1.0.11 Java package leaves the normal model names unchanged but removes the extra generator prefix from eight components that already start with `Ivoa` or `Skao`.
* The OpenAPI 1.0.11 Python client renames 61 generated model classes with the `Ivoa` prefix. The eight components that already carried a prefix retain their existing names.
* The broker is still pinned to OpenAPI 1.0.10 in `config.yaml`.
* Four Java files reference five of the renamed generated classes.
* Forty-three Python files import generated models: 37 under `tests/python` and six under `demo/bin`. They contain 116 import statements across 14 model modules, including ten renamed submodule paths.
* Imports from `calycopis_openapi_client.wrappers` do not change: those hand-written wrapper classes keep their existing names.
* Two unrelated files under `notes/zrq/` already have local changes. They are not part of this plan and must remain untouched.

## Changes

### Versions

Update `config.yaml`:

 * `openapi.schema.version` to `1.0.11`;
 * `openapi.python.version` to `1.0.11.dev0`;
 * `openapi.spring.version` to `1.0.11-SNAPSHOT`;
 * `broker.version` to `1.0.11-SNAPSHOT`.

The POM and Python requirements already take these values from the environment, so they do not need version edits. Update the current version references in `AGENTS.md`.

### Java

The changed generated classes used by the broker are:

| Current generated name | New generated name |
|---|---|
| `IvoaIvoaDataResource` | `IvoaDataResource` |
| `IvoaIvoaDataResourceBlock` | `IvoaDataResourceBlock` |
| `IvoaIvoaObsCoreItem` | `IvoaObsCoreItem` |
| `IvoaIvoaDataLinkItem` | `IvoaDataLinkItem` |
| `IvoaSkaoDataResource` | `SkaoDataResource` |

Update imports, constructor calls, method signatures, casts, comments and log messages in:

 * `engine/entities/data/ivoa/IvoaDataResource.java`
 * `engine/entities/data/ivoa/IvoaDataResourceEntity.java`
 * `engine/entities/data/ivoa/IvoaDataResourceValidatorImpl.java`
 * `engine/entities/data/ivoa/mock/MockIvoaDataResourceValidatorImpl.java`

The other three renamed generated classes (`SkaoDataResourceBlock`, `SkaoChecksumItem`, `SkaoReplicaItem`) are not referenced by the broker.

#### Name collision

The broker package `net.ivoa.calycopis.broker.engine.entities.data.ivoa` already declares its own `IvoaDataResource` interface. The generated model becomes `IvoaDataResource` as well.

Keep the broker interface and its name. In `IvoaDataResourceEntity` and `IvoaDataResourceValidatorImpl`, do not import the generated `IvoaDataResource`; refer to it by fully qualified name. The unqualified `IvoaDataResource` in those files remains the broker interface, including its `KIND_DISCRIMINATOR`. `MockIvoaDataResourceValidatorImpl` is in a different package and can import the generated class normally.

Renaming the broker's own interface is out of scope and would be a separate API change.

### Python integration tests and demo client

Update every generated-model import and use in the 37 test files and six demo scripts. Replace constructor calls, annotations and other references using the same import-aware mapping.

Typical mappings:

| Current generated name | New generated name |
|---|---|
| `ComponentMetadata` | `IvoaComponentMetadata` |
| `DockerImageSpec` | `IvoaDockerImageSpec` |
| `ExecutionRequest` | `IvoaExecutionRequest` |
| `OfferSetResponse` | `IvoaOfferSetResponse` |
| `RequestedScheduleBlock` | `IvoaRequestedScheduleBlock` |
| `RequestedScheduleItem` | `IvoaRequestedScheduleItem` |
| `SimpleComputeCores` | `IvoaSimpleComputeCores` |
| `SimpleComputeMemory` | `IvoaSimpleComputeMemory` |
| `SimpleExecutionSessionPhase` | `IvoaSimpleExecutionSessionPhase` |
| `SimpleMinMaxFloatCost` | `IvoaSimpleMinMaxFloatCost` |
| `SimpleMinMaxFloatMetric` | `IvoaSimpleMinMaxFloatMetric` |
| `SimpleStorageSize` | `IvoaSimpleStorageSize` |
| `DockerInternalPort` | `IvoaDockerInternalPort` |
| `DockerNetworkPort` | `IvoaDockerNetworkPort` |
| `DockerNetworkSpec` | `IvoaDockerNetworkSpec` |
| `AbstractExecutionSession` | `IvoaAbstractExecutionSession` |

Change the corresponding submodule paths as well, for example `calycopis_openapi_client.models.component_metadata` becomes `calycopis_openapi_client.models.ivoa_component_metadata`.

Keep these unchanged:

 * wrapper imports such as `DockerContainer`, `SimpleComputeResource`, `IvoaDataResource`, `SkaoDataResource` and the other classes imported from `calycopis_openapi_client.wrappers`;
 * the generated exception classes `IvoaDataResource`, `IvoaDataResourceBlock`, `IvoaObsCoreItem`, `IvoaDataLinkItem`, `SkaoDataResource`, `SkaoDataResourceBlock`, `SkaoChecksumItem` and `SkaoReplicaItem`;
 * references to those exceptions through `calycopis_openapi_client.models`.

Do not use a blanket search-and-replace across a file: the same simple names occur both as generated models and as wrapper classes. Determine the replacement from the name's import source.

Also update the typed-model example in `demo/USER-AGENT.md`.

### Documentation

Update current documentation that names the generated model classes, including the schema overview and API descriptions in `AGENTS.md` and current demo documentation. Leave historical plan documents, notes and the RFC 9457 evaluation record as historical records.

Apply the repository's licence, copyright-year and `AIMetrics` rules to every modified file.

## Verification

1. Confirm the OpenAPI 1.0.11 Spring package and Python wheel are available in the local Maven repository and test environment. Build them from the merged OpenAPI clone if they are not.
2. Run the Java build and tests after sourcing the updated versions:
   * confirm `calycopis-openapi-spring:1.0.11-SNAPSHOT` is resolved;
   * run the full Java test suite;
   * confirm the broker package still compiles with the generated `IvoaDataResource` referenced by fully qualified name.
3. Check the Python environment contains `calycopis_openapi_client==1.0.11.dev0`.
4. Run `pytest --collect-only` across `tests/python` to catch every stale generated-model import, including the docker and states suites.
5. Run the CI-equivalent suites against a broker built from this branch:
   * mock profile: `pytest -v any mock`;
   * docker profile: `pytest -v docker any`.
   Run the states suite if the environment provides database access.
6. Import-check the demo helper modules against the installed wheel.
7. Search broker source and tests for the old generated names and module paths. Historical plans, notes and the RFC 9457 record are expected to retain them.
8. Confirm imports from the wrapper layer and the eight preserved model names are unchanged.
9. Run `git diff --check`, confirm the pre-existing `notes/zrq/` changes remain unstaged, and review the final diff for unintended API or configuration changes.

## Public API and compatibility

* The HTTP request and response bodies are unchanged, including discriminator `kind` values.
* The broker's Java behaviour and persistence schema are unchanged.
* Java code that refers to the five affected generated classes must use their new names; the broker's own `IvoaDataResource` interface keeps its name.
* Python callers importing generated models use the new `Ivoa` names. Callers using the wrapper classes keep the existing wrapper API.
* No database migration, endpoint, or JSON/YAML format change.

## Out of scope

* Renaming the broker's own `IvoaDataResource` interface or other domain types.
* Renaming the hand-written Python wrapper classes.
* Changing the OpenAPI schema or regenerating its packages.
* Changing serialized payloads or discriminator values.
* Updating unrelated dependencies or Maven configuration.
* Rewriting historical plans, notes or evaluation records.
* The existing `notes/zrq/` working-tree changes.

## Status

status: implemented
details: Implemented in [`7dae8930`](https://github.com/Zarquan/Calycopis-broker-uksrc/commit/7dae893045f5d6e883f82bebf13e4b3fc131172e) and opened as [PR #271](https://github.com/uksrc/Calycopis-broker/pull/271). Java tests pass (217); Python mock/any (226) and docker/any (232) pass; the state suite passes 18 with 9 environment skips, and its mock-only test passes under the mock profile. All 317 tests collect. No plan items remain open.

## AIMetrics

```text
AIMetrics: [
    {
    "timestamp": "2026-12-22T17:43:28",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 100,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-23T10:31:01",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 5,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-23T10:39:59",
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
