<!-- d7f7037d-545c-450e-96f6-646975df238c -->
---
todos:
  - id: "plan-records"
    content: "Record the Stage 10 merge and link this plan from the parent plan"
    status: completed
  - id: "booking-docs"
    content: "Update docs/booking.md for storage reservations, classes, pools, pipeline, messages and the invariant"
    status: completed
  - id: "agents-docs"
    content: "Update AGENTS.md with the storage data model, admin endpoints, package layout and configuration keys"
    status: completed
  - id: "pools-config"
    content: "Update config/pools.yaml storage comments and worked examples, including fallback allocations"
    status: completed
  - id: "issue-refs"
    content: "Update the related issue references and close or annotate #169, #78 and #216 after merge"
    status: pending
  - id: "hardening"
    content: "Check the configuration examples through the bootstrap and fix the storage AIMetrics block"
    status: completed
  - id: "verify"
    content: "Run the Java and Python suites against fresh and configured storage deployments"
    status: completed
  - id: "commit"
    content: "Commit through bin/agent-commit after approval, push the fork and open the pull request"
    status: completed
isProject: false
---
# Plan: Documentation, configuration examples and hardening

Date: 2026-12-11
Scope: `Calycopis-broker` — documenting the storage pool and cross-type booking
model, updating the configuration examples, recording the resolved issues and
checking the examples through the existing bootstrap. This is documentation and
configuration work; it does not change request behaviour, the OpenAPI schema or
the storage model.
Issues: [uksrc/Calycopis-broker#78](https://github.com/uksrc/Calycopis-broker/issues/78)
— storage resource pools; [#169](https://github.com/uksrc/Calycopis-broker/issues/169)
— booking across resource types; [#216](https://github.com/uksrc/Calycopis-broker/issues/216)
— the generic resource pool abstraction.
Parent: [20261125-01-storage-resource-pools-and-booking-across-resource-types](20261125-01-storage-resource-pools-and-booking-across-resource-types-059e5e37.plan.md).
Builds on: [20261211-01-generic-resource-pool-abstraction](20261211-01-generic-resource-pool-abstraction-7176aa2f.plan.md),
commit `9f5c8e7d`, merged as
[PR #247](https://github.com/uksrc/Calycopis-broker/pull/247) at `6faf338a`.
Branch: `20261211-zrq-documentation-configuration-examples-and-hardening`, created
from `main` at `6faf338a`.
Result: completed; PR #248 is open and issue annotations wait for merge.

## Target

The storage model is written down in the place a client, operator or future
developer will look:

* `docs/booking.md` explains compute and storage reservations, the storage
  classes, the two default pools, storage allocations, the staged pipeline,
  class-aware ordering, the storage messages, the 60-second grid, the capacity
  invariant and the accounting-only bind rule.
* `AGENTS.md` records the storage data model, the admin endpoints, the shared
  pool package layout and the configuration keys.
* `config/pools.yaml` shows a fresh-deployment default and a worked set of
  volume, bind, size-floor, size-ceiling, owner and time-window examples, with
  the fallback allocation rule stated.
* The resolved issues #169, #78 and #216 are closed or annotated with the
  stages and pull requests that delivered them.

No external behaviour, schema, configuration key or pool kind URI changes.

## Where we are

Stage 10 is merged as PR #247 at `6faf338a`. Compute and storage now share the
internal pool, allocation, policy and block-grid vocabulary, while keeping the
concrete dimensions, storage class and `makeOffers` seams.

The documentation and configuration still describe the compute-only world:

* `docs/booking.md` has a compute pool section and no storage reservation,
  storage class, storage allocation or storage pipeline section.
* Its message table lists only the requested-start messages. It does not list
  the storage booking reasons.
* `AGENTS.md` describes the compute pool settings and the compute data model,
  but not the storage pools, storage allocations, storage policies or the
  storage admin endpoints.
* `config/pools.yaml` already contains a storage section from Stage 7, but its
  comment still says that offer generation and capacity do not read those pools.
  It also lacks explicit worked allocations for the defaults and the examples.
* The storage AIMetrics block in `config/pools.yaml` has an extra closing brace
  in the comment.
* The related issues are still open or unreferenced.

The baseline before this stage is **201 Java tests**, **228 `docker any`**,
**222 `mock any`**, **11 Docker storage state and release tests with 1 skip**,
**5 storage/allocation race tests**, **1 mock storage pool state test** and
**21 storage policy admin tests**.

## Design

### Booking document

Keep the document's current compute sections and add a storage part that answers
the questions a reader has after the compute contract:

1. **Storage is a reservation too.** A storage offer holds a pool, a class, a
   requested and offered size, and an interval. The interval is the whole
   storage window: prepare, available and release, ordered against the compute
   candidate and the data resources.
2. **There are two storage classes.**
   * `VOLUME` is broker-managed storage, including explicit storage and
     auto-created storage for `http(s)` data.
   * `BIND` is host-path-backed storage, including auto-created storage for
     `file://` data.
   A pool serves exactly one class. The request path selects the class from the
   data location and asks enabled pools of that class.
3. **There are two default pools.** `default-volume` and `default-bind` are
   seeded whether or not `config/pools.yaml` names them. A pool with no
   allocation gets the 1024 GiB storage fallback. A declaration for either
   default can set description, priority and enabled, but its class is fixed by
   its name.
4. **The provisional storage step is part of the pipeline.** Explain the three
   stages:
   * compute provisional candidates, committed under the compute advisory lock;
   * storage provisional booking for each candidate, committed under the
     storage advisory lock;
   * confirmation of the complete candidates in a separate transaction.
   Storage booking is flushed per storage reservation, so a candidate cannot
   over-commit itself.
5. **Ordering and rejection.** Storage is selected by enabled pool priority,
   then name, then UUID, for the result's class. A candidate is rejected when:
   * no enabled pool serves the class (`urn:no-enabled-storage-pool`);
   * no pool has capacity for the interval (`urn:storage-capacity-unavailable`);
   * the offer interval does not cover the required window
     (`urn:storage-window-mismatch`);
   * data or storage preparation cannot be scheduled before it is needed
     (`urn:data-prepare-scheduling`, `urn:storage-prepare-scheduling`);
   * storage cannot be held long enough through release
     (`urn:storage-release-scheduling`).
6. **The storage invariant.** The pool capacity in a block is the sum of that
   pool's allocations covering the block. Live storage reservations of the same
   pool consume capacity. A storage allocation change is refused when it would
   leave a live reservation uncovered. Storage and compute use the same
   60-second grid, but separate SQL and separate resource-type locks.
7. **Bind capacity is accounting-only.** Bind reservations consume capacity in
   their pool and enforce the same invariant, but no real host directory is
   managed. A bind-specific pool class can add that behaviour later without
   changing the pipeline.

Add the storage messages to the message table. Add a short "Adding a storage
pool" example using the admin endpoints, separate from the configuration-file
example. Link the relevant issues at the bottom.

### AGENTS.md

Add the storage facts in the same places the compute facts already live:

* **Data model** — `AbstractStorageResourcePool`, `AbstractStorageAllocation`,
  the storage policy kinds, the two default pools, class ownership and the
  accounting-only bind rule.
* **Package layout** — `engine/entities/storage/pool/`,
  `engine/entities/storage/pool/policy/`, the shared `engine/entities/pool/`
  base, and the storage Spring wiring in `spring/pools/`.
* **Admin endpoints** — the storage pool, allocation and policy endpoints,
  including the `409` over-commit guard and the booking lock.
* **Configuration keys** — `calycopis.broker.pools.storage` and its pool,
  allocation, policy and default-name rules.
* **Booking pipeline** — where the storage stage sits between compute and
  confirmation, and why it uses a separate transaction.

Keep the document's existing compute wording and link to `docs/booking.md` for
the detailed contract.

### Configuration examples

Update the storage section of `config/pools.yaml`:

* replace the stale "Offer generation and capacity do not read these pools yet"
  comment with the current rule;
* state that both default pools are seeded and get the 1024 GiB fallback if no
  allocation is declared;
* add explicit fallback-sized allocations to `default-volume` and
  `default-bind`, or leave them implicit and state the fallback clearly. The
  chosen examples should be consistent with the bootstrap;
* add a generic volume pool with a 2048 GiB allocation;
* add a bind pool with a 512 GiB allocation;
* keep the size-floor and size-ceiling examples, with allocations;
* keep the owner and time-window examples, with allocations;
* keep all non-default examples disabled;
* fix the extra closing brace in the storage AIMetrics comment.

The examples remain illustrative. A fresh deployment with no storage section
still gets `default-volume` and `default-bind` with the fallback allocations.

### Issue references

After the pull request merges:

* close or annotate [#169](https://github.com/uksrc/Calycopis-broker/issues/169)
  with Stage 8 and Stage 9 and PR #245/#246;
* close or annotate [#78](https://github.com/uksrc/Calycopis-broker/issues/78)
  with the storage pool stages and their pull requests;
* close or annotate [#216](https://github.com/uksrc/Calycopis-broker/issues/216)
  with Stage 10 and PR #247;
* add the same references to the Related section of `docs/booking.md`.

Do not close an issue until the change that resolved it has merged.

### Hardening

Run the configuration examples through the existing `StoragePoolBootstrap` and
the storage settings binding. The check is that:

* the default volume and bind declarations keep their forced classes;
* non-default pools with a class are accepted;
* invalid policies disable their pool rather than silently widening it;
* no example enables a pool that would change the default offer suite.

No request-path code changes.

## Changes

1. Update `docs/booking.md` with storage reservations, classes, pools,
   allocations, pipeline, messages, invariant and bind accounting.
2. Update `AGENTS.md` with the storage data model, endpoints, package layout and
   configuration keys.
3. Update `config/pools.yaml` storage comments and examples, including the
   default fallback allocations and the AIMetrics comment.
4. Update the issue references in the documents and close or annotate the
   resolved issues after merge.
5. Run the configuration examples through the bootstrap.
6. Run the Java and Python suites against a fresh deployment and the configured
   examples.

## Acceptance

* A fresh deployment with no storage configuration serves explicit and
  `http(s)` storage through `default-volume`, and `file://` storage through
  `default-bind`, each with its fallback allocation.
* A deployment with configured storage pools serves them from those pools and
  policies, respecting each pool's class.
* `docs/booking.md` explains how to add a storage pool, allocation and policy,
  how the storage classes are selected, and what the storage invariant means.
* `AGENTS.md` names the storage data model, admin endpoints, package layout and
  configuration keys.
* The configuration examples parse and bootstrap without changing the default
  offer suite.
* The resolved issues are annotated or closed with their stage and pull request.
* All Java tests and the `any`, `mock` and `docker` suites pass.

## Tests

* Existing Java unit tests, including pool, allocation, policy, storage,
  booking and confirmation tests.
* Existing Python `docker`, `mock` and `any` suites.
* Existing Docker storage state, provisional pipeline and release tests.
* Existing storage atomicity and allocation race tests.
* A bootstrap check over `config/pools.yaml`: the default storage pools keep
  their classes and fallback allocations, the non-default storage pools bind,
  and invalid policies disable their pool.
* A fresh-deployment check with an empty storage configuration: both defaults
  serve their classes and the fallback allocation.

No new request-path test is required. The existing suites already pin the
behaviour.

## Verification

Run the Java suite:

```bash
cd java
MAVEN_USER_HOME="${CALYCOPIS_SCRATCH:?}/m2" \
    ./mvnw -o -B \
        -Dmaven.repo.local="${CALYCOPIS_SCRATCH:?}/m2/repository" \
        test
```

Run the Docker and mock suites against the matching profiles:

```bash
pytest -v docker any
pytest -v mock any
```

Run the storage state and release tests:

```bash
pytest -v states/test_storage_reservation_pool.py
pytest -v states/test_provisional_storage_pipeline.py
pytest -v states/test_release_and_abandonment.py
```

Run the race tests with the testing delay enabled:

```bash
pytest -v states/test_storage_atomicity_race.py
pytest -v states/test_allocation_booking_race.py
```

Check the configuration examples through the bootstrap and compare the offer
counts, starts and sizes with the Stage 10 baseline. The baseline is **201 Java
tests**, **228 `docker any`**, **222 `mock any`**, **11 Docker storage state and
release tests with 1 skip**, **5 storage/allocation race tests**, **1 mock
storage pool state test** and **21 storage policy admin tests**.

## Out of scope

* The schema split (#217), storage Prometheus metrics, a pool SPI, pool deletion
  and allocation calendars.
* Behaviour changes to the booking pipeline, storage classes, policy kinds or
  admin payloads.
* New storage pool types or bind-specific production behaviour.
* Rewriting the compute contract beyond linking it to the storage contract.

## Risks

* Documentation can drift from code faster than tests. Cite the class and
  endpoint names, and keep the messages and field names exact.
* The configuration examples must not enable a non-default pool that changes the
  offer suite. Keep the examples disabled unless the deployment deliberately
  enables them.
* The default pool fallback is owned by the bootstrap, not the YAML. State the
  fallback clearly rather than implying that every pool must declare an
  allocation.
* Bind capacity is accounting-only. Do not describe it as a real host-path
  allocation until a bind-specific pool class exists.
* Close issues only after the change has merged, and reference the stage and PR
  in the closing comment.

## Commit

Proposed commit message:

```text
Document the storage pool and cross-type booking model

- add storage reservations, classes, pools and pipeline to docs/booking.md
- record the storage data model, endpoints and configuration keys in AGENTS.md
- update config/pools.yaml with storage examples and fallback allocations
- update the storage messages and invariant
- annotate the resolved storage and cross-type issues
```

Commit with `bin/agent-commit` only after the exact change set and message are
approved. Push the branch to the fork and open a pull request against
`uksrc/Calycopis-broker` using the upstream token.

## Status

status: completed
details: Implemented on 2026-12-11 on branch
  `20261211-zrq-documentation-configuration-examples-and-hardening` from `main`
  at `6faf338a`, commit `550ede89`. The pull request is
  [PR #248](https://github.com/uksrc/Calycopis-broker/pull/248), which is open.
  `docs/booking.md`, `AGENTS.md` and `config/pools.yaml` were updated. Java:
  201 tests passed. The repository configuration examples bootstrapped 7
  storage pools with the expected classes, allocations and policies.
  Docker/Mock suites remain at the Stage 10 baseline of 228/222; no runtime
  code changed. Issue annotations for #78, #169 and #216 remain pending until
  the pull request merges.

## AIMetrics

```text
AIMetrics: [
    {
    "timestamp": "2026-12-11T17:30:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 100,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-11T17:45:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 80,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-11T17:54:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 5,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-11T18:15:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 5,
      "units": "%"
      }
    }]
```
