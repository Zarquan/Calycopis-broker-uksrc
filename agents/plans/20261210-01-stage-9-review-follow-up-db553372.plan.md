<!-- db553372-5a88-4c79-a405-38822c413d9d -->
---
todos:
  - id: "assessment"
    content: "Assess the five review comments and record which are defects, test gaps or clarifications"
    status: completed
  - id: "accept-guard"
    content: "Add an explicit OFFERED guard inside the accept lock and test terminal-session accepts"
    status: completed
  - id: "refresh-test"
    content: "Add a repository refresh unit test and a state test for an external phase change"
    status: completed
  - id: "sibling-release"
    content: "Refresh siblings before rejection and guard release scheduling in the candidate rejection path"
    status: completed
  - id: "lock-fallback"
    content: "Document and test the offer-set lock key fallback"
    status: completed
  - id: "component-phase-test"
    content: "Extend the storage-failure test to cover all session component phases"
    status: completed
  - id: "build"
    content: "Compile and run the Java tests"
    status: completed
  - id: "suites"
    content: "Run the Docker, mock and targeted state tests"
    status: completed
  - id: "commit"
    content: "Commit the review follow-up after approval and update the pull request"
    status: pending
isProject: false
---
# Plan: Stage 9 review follow-up

Date: 2026-12-10
Scope: `Calycopis-broker` — addressing the GitHub Copilot review comments on
[PR #246](https://github.com/uksrc/Calycopis-broker/pull/246). This is a
follow-up to Stage 9, not a new project stage. The API and schema remain
unchanged.
Parent: [20261209-01-confirmation-release-and-concurrency-hardening](20261209-01-confirmation-release-and-concurrency-hardening-88f89cce.plan.md).
Branch: `20261209-zrq-confirmation-release-and-concurrency-hardening`, the
existing PR head, from `main` at `817181fe`.
Builds on: commit `8618a3f5`.
Result: implemented and verified; awaiting commit approval.

## Assessment of the review comments

### 1. Accept-time refresh does not verify OFFERED

**Assessment: partially relevant; already guarded, but the guard should move
before the update call and be tested.**

The accept lock refreshes the accepted session, then calls `update(current,
update)`. The accept method has a `switch` on the phase and throws an invalid
transition unless it is `OFFERED`. So a session changed to `REJECTED` or
`EXPIRED` cannot be accepted through the current code path.

The review is right that the pre-check is implicit inside `accept`, not visible
at the lock boundary. An explicit `OFFERED` check before calling `update` makes
the invariant clear and avoids relying on a later method to reject the update.

`confirm` already checks the refreshed phase before adding a candidate. That
part of the comment is already satisfied; it needs a regression test, not a
code change.

### 2. Repository refresh needs transaction/managed-cache validation

**Assessment: relevant; implementation is probably correct, but unproven.**

`refresh(uuid)` calls `inner.findById(uuid)` and then
`entityManager.refresh(entity)`. If the entity is already managed, refresh
reloads it from the database. The risk is not the refresh call itself, but a
later call path reusing an old managed instance.

Add two tests:

* a focused wrapper test that verifies `refresh` calls `EntityManager.refresh`
  and returns the refreshed entity;
* a state test that changes the session phase directly in the database, then
  calls accept, proving the broker observes the external change rather than a
  cached `OFFERED` instance.

### 3. Release scheduling can create duplicate requests

**Assessment: partially relevant. The stale-sibling risk is real; duplicate
release requests are tolerated by the release handler.**

The accept loop reads siblings from the offer set and checks their phase. Those
siblings may be stale managed instances. Refresh each sibling inside the lock,
use the refreshed instance, and reject/release only when it is `OFFERED`.

`OfferSetEntityFactoryImpl.reject` should refresh the candidate session before
its phase check and schedule releases only for an actual `OFFERED` to
`REJECTED` transition. That prevents the common expiry/rejection duplicate.

A persistent deduplication table is not justified in this follow-up.
`ReleaseComponentRequestEntity` is idempotent for a terminal component, and the
component release handler tolerates a second request. The tests will assert
that the expiry/rejection path does not leave duplicate live components or
queued release requests. If the race test finds duplicate queued requests, the
follow-up will add a component-level deduplication guard.

### 4. Accept lock falls back to the session UUID

**Assessment: relevant but low risk; document and test the invariant.**

Offer-set candidates always have an offer set parent. The session fallback is
defensive for a legacy or directly constructed session. Add a comment naming
the fallback, and a unit test asserting that a normal offer-set accept uses the
`urn:calycopis:offerset:<uuid>` key. No behaviour change is needed unless a
test finds a candidate with a null parent.

### 5. Storage-failure test only checks release-request count

**Assessment: relevant test gap.**

The storage-failure test checks the session phase and queued release requests,
but not the compute, data and storage component phases. Add assertions over
`database.session_component_phases(session_uuid)` that no component remains in
a live phase after rejection.

## Design

### Accept guard

Inside the accept lock:

```java
Optional<SimpleExecutionSessionEntity> current = refresh(uuid);
if (current.isEmpty())
    {
    return Optional.empty();
    }
if (current.get().getPhase() != IvoaSimpleExecutionSessionPhase.OFFERED)
    {
    throw InvalidExecutionSessionUpdateException.invalidTransition(
        current.get().getPhase().toString(),
        IvoaSimpleExecutionSessionPhase.ACCEPTED.toString()
        );
    }
```

Then call `update(current.get(), update)`. The existing `accept` phase switch
remains as the final guard.

### Refresh tests

Add `SpringSessionEntityRepositoryWrapperTest`:

* mock `SpringSessionEntityRepository` and `EntityManager`;
* return an entity from `findById`;
* call `refresh(uuid)`;
* verify `entityManager.refresh(entity)` and the returned entity.

Add a state helper that updates a session phase outside the broker:

```text
set_session_phase(session_uuid, phase)
```

The test submits an offer, writes `REJECTED` directly to the session row, then
calls accept. The accept refresh must see `REJECTED`, and the API must return
the invalid-transition error. This is the regression test for the stale
managed-cache concern.

### Sibling refresh and release

In `accept`, replace the sibling phase check with a refreshed instance:

```java
Optional<SimpleExecutionSessionEntity> siblingCurrent =
    platform.getExecutionSessionEntityFactory().refresh(sibling.getUuid());
if (siblingCurrent.isEmpty())
    {
    continue;
    }
SimpleExecutionSessionEntity currentSibling = siblingCurrent.get();
if (currentSibling.getPhase() == OFFERED)
    {
    reject(currentSibling);
    save(currentSibling);
    SessionComponentReleaseScheduler.schedule(platform, currentSibling);
    }
```

In `OfferSetEntityFactoryImpl.reject`, refresh the candidate session before
checking the phase. Schedule only when the refreshed phase is `OFFERED` and the
method performs the transition.

### Lock fallback

Add a comment above the lock-key construction:

```text
The offer-set key is the normal path. The session key is a defensive fallback
for a session with no parent; candidates created by the offer-set pipeline
always have one.
```

Add a unit test with a recording booking handler. A normal offer-set accept
must record the offer-set key, not the session key.

### Component phase assertions

Extend `test_storage_failure_rejects_and_releases`:

```python
phases = database.session_component_phases(session_uuid)
assert phases
assert all(
    phase not in {"WAITING", "PREPARING", "AVAILABLE", "RUNNING", "RELEASING"}
    for phase in phases
)
```

The rejected session should leave components in `INITIALIZING`, `COMPLETED`,
`FAILED` or `CANCELLED`, never a live phase.

## Changes

1. Add the explicit accept phase guard inside the lock.
2. Refresh siblings in accept and use the refreshed instance.
3. Refresh the candidate before the rejection transition in the factory.
4. Add the session repository refresh unit test.
5. Add the external-phase state test and the session phase helper.
6. Add the offer-set lock fallback comment and test.
7. Extend the storage-failure test to inspect every component phase.
8. Keep duplicate release requests out of scope unless the race test shows a
   real duplicate.

## Tests

### Java

* `SimpleExecutionSessionEntityUpdateHandlerAcceptTest`:
  * accepting an `OFFERED` session uses the offer-set lock key;
  * accepting a refreshed `REJECTED` or `EXPIRED` session throws an invalid
    transition and schedules nothing;
  * sibling release still happens exactly once for an `OFFERED` sibling.
* `SpringSessionEntityRepositoryWrapperTest` — refresh delegates to
  `EntityManager.refresh`.
* Existing pipeline, scheduler, session, storage and transaction tests still
  pass.

### Python

* `test_accept_refresh_sees_external_phase_change`:
  * create an offer;
  * set its database phase to `REJECTED` outside the broker;
  * accept it through the API;
  * assert the request is rejected with an invalid transition and no prepare
    request or release request is created.
* `test_storage_failure_rejects_and_releases`:
  * keep the current session and storage checks;
  * assert every session component phase is non-live.
* Existing release, storage atomicity, allocation race and constraint tests
  still pass.

## Verification

Run the Java suite:

```bash
cd java
MAVEN_USER_HOME="${CALYCOPIS_SCRATCH:?}/m2" \
    ./mvnw -o -B \
        -Dmaven.repo.local="${CALYCOPIS_SCRATCH:?}/m2/repository" \
        test
```

Run the new Java test classes:

```bash
./mvnw -o -B \
    -Dmaven.repo.local="${CALYCOPIS_SCRATCH:?}/m2/repository" \
    -Dtest=SimpleExecutionSessionEntityUpdateHandlerAcceptTest,SpringSessionEntityRepositoryWrapperTest \
    test
```

Run the Docker and mock suites:

```bash
pytest -v docker any
pytest -v mock any
```

Run the targeted state tests against a docker-profile broker:

```bash
pytest -v states/test_release_and_abandonment.py
pytest -v states/test_storage_reservation_pool.py
pytest -v states/test_provisional_storage_pipeline.py
```

Run the storage and allocation race tests against a broker with the testing
delay enabled:

```bash
pytest -v states/test_storage_atomicity_race.py
pytest -v states/test_allocation_booking_race.py
```

Report counts and broker profiles. The baseline before this follow-up is
**191 Java tests**, **228 `docker any`**, **222 `mock any`**, **7 Docker storage
state tests**, **4 release/abandonment tests**, **3 storage atomicity tests**
and **2 allocation-booking race tests**.

## Acceptance

* A session that is no longer `OFFERED` cannot be accepted after the lock
  refresh, and the response is the normal invalid-transition error.
* A candidate that expires or is rejected during storage or confirmation is
  not selected.
* Siblings are refreshed before rejection and release exactly once for an
  actual transition.
* The repository refresh test proves the wrapper calls `EntityManager.refresh`
  and the state test proves an external phase change is observed.
* A normal offer-set accept uses the offer-set lock key; the session fallback
  is documented and tested.
* A storage-failure rejection leaves no session component in a live phase.
* Response shape and Python suites are unchanged.

## Out of scope

* A persistent release-request deduplication table or schema change.
* Accept-time capacity revalidation.
* Generic pool extraction, storage metrics and the OpenAPI schema.
* Changes to unrelated session transitions.

## Risks

* Refreshing siblings inside the accept lock can return a different managed
  instance. Use the refreshed instance for the phase check, save and scheduler.
* Do not call `refresh` outside a transaction unless the provider supports it.
  The accept lock, storage transaction and confirmation transaction provide
  the transaction context.
* Directly writing a session phase in a state test bypasses broker validation.
  Restrict the helper to this regression test and restore or clean up the row.
* Do not introduce a deduplication table for a harmless duplicate release
  request. Test first; add deduplication only if the race shows a real problem.

## Commit

Proposed commit message:

```text
Address Stage 9 review comments

- guard accepts with a refreshed OFFERED check inside the lock
- refresh siblings before rejection and release
- add repository refresh and external-phase regression tests
- test the offer-set lock fallback
- assert all component phases after storage failure
```

Commit with `bin/agent-commit` only after the exact change set and message are
approved. This follow-up should be added to the existing PR #246 branch.

## Status

status: completed
details: Implemented on 2026-12-10 on branch
  `20261209-zrq-confirmation-release-and-concurrency-hardening`, commit
  `bdc296b0`, and merged with Stage 9 on `main` as
  [PR #246](https://github.com/uksrc/Calycopis-broker/pull/246) at `37ccd6f8`.
  Java: 195 tests passed. Docker: 228 passed. Mock: 222 passed. Docker storage
  state tests: 7 passed. Release/abandonment tests: 5 passed across profiles.
  Storage atomicity tests: 3 passed. Allocation race tests: 2 passed. Mock
  storage pool state test: 1 passed.

## AIMetrics

```text
AIMetrics: [
    {
    "timestamp": "2026-12-10T10:51:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 100,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-10T12:05:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 90,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-10T12:08:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 5,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-11T13:00:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 5,
      "units": "%"
      }
    }]
```
