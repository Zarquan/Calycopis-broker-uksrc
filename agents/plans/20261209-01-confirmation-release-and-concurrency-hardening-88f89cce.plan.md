<!-- 88f89cce-928a-4922-9305-c25b8c8a156c -->
---
todos:
  - id: "plan-records"
    content: "Record the Stage 8 merge and link this plan from the parent plan"
    status: completed
  - id: "release-scheduler"
    content: "Add one component release scheduler and use it for expiry, rejection and sibling release"
    status: completed
  - id: "expiry-coverage"
    content: "Create the expiry request for every provisional candidate before later entity builds"
    status: completed
  - id: "freshness"
    content: "Re-select candidates inside the storage and confirmation transactions and skip non-live sessions"
    status: completed
  - id: "confirmation-release"
    content: "Reject unselected candidates during confirmation and schedule their component releases"
    status: completed
  - id: "accept-release"
    content: "Serialize accepts per offer set and release the compute and storage components of siblings"
    status: completed
  - id: "diagnostics"
    content: "Add stage-boundary and advisory-lock diagnostics without changing the API"
    status: completed
  - id: "allocation-race"
    content: "Verify allocation updates and deletes share the booking lock with reservations"
    status: completed
  - id: "java-tests"
    content: "Add scheduler, expiry, confirmation and accept-release unit tests"
    status: completed
  - id: "python-tests"
    content: "Add release/abandonment, storage and mixed atomicity, and allocation-booking race tests"
    status: completed
  - id: "build"
    content: "Compile and run the Java tests"
    status: completed
  - id: "suites"
    content: "Run the docker and mock suites and the configured state tests"
    status: completed
  - id: "commit"
    content: "Commit through bin/agent-commit after approval, push the fork and open the pull request"
    status: pending
isProject: false
---
# Plan: Confirmation, release and concurrency hardening

Date: 2026-12-09
Scope: `Calycopis-broker` — confirmation rejection, component release scheduling,
expiry coverage, stale provisional candidates, sibling acceptance, advisory-lock
diagnostics, and the concurrency tests for storage, mixed compute/storage and
allocation writes. The API shape, the OpenAPI schema, the generic pool
abstraction and storage metrics are untouched.
Issues: [uksrc/Calycopis-broker#78](https://github.com/uksrc/Calycopis-broker/issues/78)
— storage resource pools; [#169](https://github.com/uksrc/Calycopis-broker/issues/169)
— booking across resource types; [#156](https://github.com/uksrc/Calycopis-broker/issues/156)
— booking atomicity; [#99](https://github.com/uksrc/Calycopis-broker/issues/99)
— lifecycle cancellation and release; [#174](https://github.com/uksrc/Calycopis-broker/issues/174)
— abandoned live sessions.
Parent: [20261125-01-storage-resource-pools-and-booking-across-resource-types](20261125-01-storage-resource-pools-and-booking-across-resource-types-059e5e37.plan.md).
Builds on: [20261208-01-the-provisional-compute-and-storage-pipeline](20261208-01-the-provisional-compute-and-storage-pipeline-5a992e75.plan.md),
implementation `f1549935`, merged as
[PR #245](https://github.com/uksrc/Calycopis-broker/pull/245) at `817181fe`.
Branch: `20261209-zrq-confirmation-release-and-concurrency-hardening`, created
from `main` at `817181fe`.
Result: implemented and verified; awaiting commit approval.

## Target

The provisional-to-confirmed lifecycle is safe under concurrency, failure and
abandonment:

1. every provisional candidate gets an expiry request before any later entity
   build can fail;
2. storage booking and confirmation re-read the candidate session inside their
   transactions, and never book or confirm a session that is no longer
   `OFFERED`;
3. a candidate rejected during storage booking, confirmation or sibling
   acceptance schedules release requests for its executable, compute, data and
   storage components;
4. accepting one offer serializes against another accept for the same offer set
   and releases the compute and storage reservations of its siblings;
5. booking and allocation writes share the existing resource-type advisory
   locks, and their stage boundaries are visible in debug logs;
6. the response shape and Python suites remain unchanged.

## Where we are

Stage 8 is merged on `main` as PR #245 at `817181fe`; its implementation commit
is `f1549935`. The pipeline now has provisional compute, provisional storage and
confirmation transactions, offer-derived storage reservations, rejected-candidate
filtering, and the direct path.

The current lifecycle still has these gaps:

* `OfferSetEntityFactoryImpl.provisionalCompute` creates the expiry request
  after the executable and compute reservation. A failure before that point
  rolls the whole transaction back, but the ordering is fragile and untested.
* `OfferSetEntityFactoryImpl.reject` sets the session to `REJECTED` and saves
  it. It does not schedule release requests for the executable, compute, data or
  storage components.
* Confirmation filters candidates with `candidate.session.isLive()` on the
  in-memory session from the compute transaction. It does not re-read the
  session inside the confirmation transaction.
* Storage booking does not re-read the session before booking. An expiry request
  that runs between the compute and storage stages can leave a storage
  reservation attached to an expired session.
* Accepting an offer rejects its siblings by phase only. It does not schedule
  release requests for the siblings' compute and storage components.
* The accept path is not serialized. Two concurrent accepts for the same offer
  set can both observe their session as `OFFERED`.
* `SpringBookingTransactionHandlerImpl` logs the lock request but not the lock
  acquisition, stage completion or stage boundaries.
* The atomicity race test covers compute-only booking. There is no storage
  over-commit race, mixed compute/storage race, mixed bind/volume race or
  allocation-write race test.
* There is no state test for a rejected storage candidate or an abandoned
  provisional candidate with storage.

The last verified baseline is **189 Java tests**, **228 `docker any`**, **222
`mock any`**, **7 docker storage state tests**, **1 mock storage pool state
test** and **21 storage policy admin tests**.

## Design

### One component release scheduler

Add one engine utility:

```text
engine/functional/processing/session/SessionComponentReleaseScheduler
```

It has one operation:

```java
public static void schedule(
    final Platform platform,
    final SimpleExecutionSessionEntity session
    );
```

It schedules `createReleaseComponentRequest` for:

* the executable;
* the compute reservation;
* each data resource;
* each storage reservation.

It does **not** change the session phase. The caller owns the phase transition:

* expiry sets `EXPIRED` and then schedules releases;
* rejection sets `REJECTED` and then schedules releases;
* sibling acceptance rejects and then schedules releases.

The scheduler is idempotent enough for this lifecycle because
`ReleaseComponentRequestEntity` treats a component that is `INITIALIZING` as
never started and a component already terminal as done. A second request for the
same component is harmless, but the callers schedule once per transition.

`ExpireSessionRequestEntity.scheduleReleaseComponents` delegates to this utility.
This removes the duplicated component loops from expiry and gives confirmation
and acceptance the same behaviour.

### Expiry coverage

In `provisionalCompute`, create the expiry request immediately after the session
is created, before the executable and compute reservation are built:

```java
SimpleExecutionSessionEntity session = ...create(...);
platform.getProcessingRequestFactory()
    .getSessionProcessingRequestFactory()
    .createExpireSessionRequest(session);
session.setExecutable(...);
...
```

A later failure in the compute transaction rolls the session and the expiry
request back together. A storage-stage failure leaves the expiry request in
place, and the rejected session is no longer `OFFERED`, so the expiry request
finishes without action.

The expiry request remains the final safety net if a pipeline stage dies
between transactions. It is not a substitute for the freshness checks below.

### Freshness before storage and confirmation

The candidate session is loaded in the compute transaction. The storage and
confirmation transactions must not trust that in-memory phase.

Add a candidate refresh step:

```java
Optional<SimpleExecutionSessionEntity> current =
    platform.getExecutionSessionEntityFactory().select(candidate.session.getUuid());
if (current.isEmpty() || current.get().getPhase() != OFFERED)
    {
    candidate.complete = false;
    continue;
    }
candidate.session = current.get();
```

Use the refreshed session:

* in `provisionalStorage`, before booking any storage result;
* in `confirm`, before sorting and selecting candidates.

If the refreshed session is not `OFFERED`, do not book storage, do not set an
invalid phase transition, and do not select the candidate. Expiry already
scheduled the release requests when it moved the session to `EXPIRED`.

### Confirmation rejection and release

In `confirm`:

1. refresh every candidate session;
2. keep only refreshed sessions that are `OFFERED` and complete;
3. sort by compute offer start, name and UUID;
4. select up to the effective limit;
5. for every unselected refreshed candidate:
   * set `REJECTED` if it is still `OFFERED`;
   * save it;
   * schedule its component releases;
6. set the offer set result to `YES` when at least one candidate is selected,
   otherwise `NO`;
7. claim the context messages and save the offer set.

`OfferSetEntityFactoryImpl.reject` does the same for storage failures:

```java
if (candidate.session.getPhase() == OFFERED)
    {
    candidate.session.setPhase(REJECTED);
    }
platform.getExecutionSessionEntityFactory().save(candidate.session);
SessionComponentReleaseScheduler.schedule(platform, candidate.session);
```

The rejected session remains in the database, but its phase makes its compute
and storage reservations non-live. The release requests move any components
that started to release.

### Sibling release on acceptance

The accept path already rejects every sibling that is still `OFFERED`. Extend it
to schedule the sibling's component releases after the rejection:

```java
if (siblingSession.getPhase() == OFFERED)
    {
    reject(siblingSession);
    SessionComponentReleaseScheduler.schedule(platform, siblingSession);
    }
```

The accepted session keeps its compute and storage reservations. The accepted
session's prepare request is scheduled after the siblings have been rejected and
released.

### Serialize accepts per offer set

Accepting one offer changes its siblings. Two concurrent accepts for the same
offer set must not both observe their session as `OFFERED`.

Add to `Platform`:

```java
BookingTransactionHandler getBookingTransactionHandler();
```

Docker and mock platforms return their existing handler. In
`SimpleExecutionSessionEntityUpdateHandlerImpl`, wrap only the `ACCEPTED`
transition:

```java
bookingTransactionHandler.book(
    "urn:calycopis:offerset:" + offerSetUuid,
    () -> acceptLocked(sessionUuid)
    );
```

Inside the lock:

1. re-select the session by UUID;
2. verify it is still `OFFERED`;
3. reject competing siblings and schedule their releases;
4. set the accepted session to `ACCEPTED`;
5. schedule its prepare request;
6. save the session.

The offer-set key is distinct from the compute and storage keys, so the accept
lock never nests inside a provisional booking transaction. The lock is released
when the accept transaction commits.

No other session transition needs this lock. Reject, cancel and fail remain as
they are.

### Lock and stage diagnostics

`SpringBookingTransactionHandlerImpl` logs:

* the stage key before taking the lock;
* lock acquisition with the `hashtext` key and resource type;
* stage completion after the supplier returns.

`OfferSetEntityFactoryImpl` logs each provisional stage boundary with the offer
set UUID and candidate count:

```text
provisional compute start/end
provisional storage start/end
confirmation start/end
```

The diagnostics are debug-only and do not change the API. They make a nested
lock or a lock held across stages visible in a broker log.

### Allocation writes and booking

The compute and storage allocation controllers already call
`BookingTransactionHandler.book` with the same resource-type key as the booking
query. That serializes an allocation update or delete against a booking on the
same resource type.

Stage 9 does not change that logic. It adds tests that prove:

* a storage allocation shrink racing a booking cannot commit against a stale
  reservation view;
* a storage allocation delete racing a booking either waits and refuses, or the
  booking is displaced by the new capacity;
* the same properties hold for compute allocations.

The allocation controllers get a debug line naming the resource-type lock when
they enter the guard.

### Accept-time revalidation

Accept-time capacity revalidation is not implemented in this stage. The
provisional booking query is protected by the resource-type lock, and the
accept path does not book new capacity. Revalidating on accept remains a future
option if the operational logs show a stale-reservation window.

## Changes

1. Add `SessionComponentReleaseScheduler` and delegate expiry to it.
2. Move the expiry request creation before executable and compute builds.
3. Add candidate refresh before storage booking and confirmation.
4. Reject unselected and failed candidates with release scheduling.
5. Release siblings in the accept path.
6. Add the platform booking-handler accessor and the per-offer-set accept lock.
7. Add stage and lock diagnostics.
8. Add the Java scheduler, pipeline, expiry and accept tests.
9. Add the Python release, abandonment, storage/mixed atomicity and allocation
   race tests.
10. Update the parent and stage plan records when implementation starts.

## Acceptance

* Every provisional candidate has an expiry request before the executable and
  compute reservation are built.
* A failed or abandoned candidate leaves no live compute or storage reservation
  after rejection or expiry.
* Confirmation rejects unselected candidates and schedules release requests for
  their executable, compute, data and storage components.
* Accepting one offer rejects its siblings and releases their compute and
  storage components.
* Two concurrent accepts for the same offer set cannot both succeed.
* Concurrent compute-only, storage-only and mixed requests, including requests
  with both storage classes, respect both invariants; no over-commit and no
  deadlock.
* A storage allocation update or delete racing a booking cannot commit against a
  stale reservation view.
* The response shape, OpenAPI schema and Python suites are unchanged.

## Tests

### Java

* `SessionComponentReleaseSchedulerTest` — release requests are scheduled for
  the executable, compute, every data resource and every storage reservation;
  the session phase is unchanged.
* `OfferSetEntityFactoryPipelineTest` — every candidate gets an expiry request;
  storage failure rejects and schedules releases; confirmation rejects
  unselected candidates and schedules releases; stale non-`OFFERED` candidates
  are skipped; the compute, storage and confirmation keys remain separate.
* `SimpleExecutionSessionEntityUpdateHandlerTest` — accepting one offer rejects
  and releases its siblings; a second accept for the same offer set fails after
  the first; the accepted session keeps its reservations.
* Existing compute offer, storage offer, policy, entity and transaction tests
  still pass.

### Python

* New `tests/python/states/test_release_and_abandonment.py`:
  * submit a storage offer, leave it unaccepted, wait for expiry, and assert the
    compute and storage reservations are no longer live;
  * submit a candidate that fails storage booking and assert it stays rejected
    with no live reservations;
  * submit two offers, accept one, and assert the siblings are rejected and
    their compute and storage components are released;
  * verify the release requests are consumed.
* New `tests/python/states/test_storage_atomicity_race.py`:
  * two concurrent compute-plus-`http(s)` requests against a one-GiB volume
    pool do not over-commit;
  * two concurrent `file://` bind requests against a one-GiB bind pool do not
    over-commit;
  * a mixed `file://` and `http(s)` request does not over-commit either pool.
* New `tests/python/states/test_allocation_booking_race.py`:
  * a storage allocation shrink racing a booking is either refused with 409 or
    displaces the booking; the invariant holds either way;
  * a storage allocation delete racing a booking cannot remove capacity beneath
    a live reservation;
  * the compute allocation equivalent behaves the same way.
* Existing `tests/python/any` response, session, allocation and policy tests
  still pass.
* Existing storage reservation pool state tests and the compute atomicity race
  test still pass.

The race tests skip, naming the missing configuration, unless the broker is
started with the testing delay and one-capacity pools they need.

## Verification

Compile and test from `${CALYCOPIS_CODE:?}`:

```bash
source bin/versions.sh config.yaml
(
    cd java
    MAVEN_USER_HOME="${CALYCOPIS_SCRATCH:?}/m2" \
        ./mvnw -o -B \
            -Dmaven.repo.local="${CALYCOPIS_SCRATCH:?}/m2/repository" \
            test
)
```

Run the new Java test classes directly:

```bash
./mvnw -o -B \
    -Dmaven.repo.local="${CALYCOPIS_SCRATCH:?}/m2/repository" \
    -Dtest=SessionComponentReleaseSchedulerTest,OfferSetEntityFactoryPipelineTest,SimpleExecutionSessionEntityUpdateHandlerTest \
    test
```

Run the Python suites against a docker-profile broker and then a mock-profile
broker:

```bash
pytest -v docker any
pytest -v mock any
```

Run the state tests against a broker configured for the race profile:

```bash
pytest -v states/test_release_and_abandonment.py
pytest -v states/test_storage_atomicity_race.py
pytest -v states/test_allocation_booking_race.py
pytest -v states/test_atomicity_race.py
pytest -v states/test_storage_reservation_pool.py
pytest -v states/test_storage_reservation_pool_mock.py
```

Report the exact broker profile and the counts. The baseline before this stage is
**189 Java tests**, **228 `docker any`**, **222 `mock any`**, **7 docker storage
state tests**, **1 mock storage pool state test** and **21 storage policy admin
tests**. The Java and Python counts rise by the new tests; the existing state
tests must keep their counts and pass.

Confirm the surfaces that should not change:

```bash
git diff --exit-code main -- \
  openapi \
  java/src/main/resources \
  java/src/main/java/net/ivoa/calycopis/broker/engine/functional/booking/compute \
  java/src/main/java/net/ivoa/calycopis/broker/engine/functional/booking/storage/simple/SimpleStorageReservationQuery.java \
  java/src/main/java/net/ivoa/calycopis/broker/spring/webapp/RequestsApiDelegateImpl.java \
  java/src/main/java/net/ivoa/calycopis/broker/spring/webapp/DirectApiDelegateImpl.java \
  java/src/main/java/net/ivoa/calycopis/broker/spring/webapp/OffersetsApiDelegateImpl.java \
  java/src/main/java/net/ivoa/calycopis/broker/spring/webapp/SessionsApiDelegateImpl.java
```

## Out of scope

* Accept-time capacity revalidation and a normal-offer accept result change.
* Generic pool extraction and the published SPI; stage 10.
* Storage metrics, schema split and historical cleanup.
* Changes to the OpenAPI schema, request/response records or the session phase
  enum.
* Pool deletion and allocation calendars.

## Risks

* This stage changes lifecycle behaviour, not just plumbing. Keep expiry,
  rejection and acceptance phase transitions explicit and test each one.
* Do not set `REJECTED` on a session that is already `EXPIRED`, `CANCELLED` or
  another terminal phase. Check the refreshed phase first.
* The release scheduler must not change the session phase. Phase ownership stays
  with expiry, rejection and acceptance.
* Duplicate release requests are tolerated by the component release handler, but
  schedule once per transition.
* The accept lock is a distinct offer-set key. Never nest it inside a compute or
  storage booking transaction.
* Re-selecting a candidate inside a transaction can return a stale managed
  object. Use the repository read inside that transaction, and do not mix the
  old candidate session with the refreshed one.
* Race tests are timing-sensitive. Use the testing delay, one-capacity pools and
  skip messages rather than relying on scheduler luck.

## Commit

Proposed commit message, subject to explicit approval of the exact change set:

```text
Harden confirmation, release and booking concurrency

- schedule component releases for rejected and unselected candidates
- create expiry requests before later candidate entity builds
- refresh candidate sessions before storage and confirmation
- serialize accepts per offer set and release accepted siblings
- add booking lock and stage boundary diagnostics
- add storage, mixed and allocation booking race tests
```

Commit with `bin/agent-commit` only after the exact change set and message are
approved. Push the branch to the fork and open a pull request against
`uksrc/Calycopis-broker` using the upstream token.

## Status

status: completed
details: Implemented on 2026-12-09 on branch
  `20261209-zrq-confirmation-release-and-concurrency-hardening`, commits
  `8618a3f5` and `bdc296b0`, and merged on `main` as
  [PR #246](https://github.com/uksrc/Calycopis-broker/pull/246) at `37ccd6f8`.
  Java: 195 tests passed. Docker: 228 passed. Mock: 222 passed. Docker storage
  state tests: 7 passed. Release/abandonment tests: 5 passed across profiles.
  Storage atomicity tests: 3 passed. Allocation-booking race tests: 2 passed.
  Compute atomicity race tests: 2 passed. Mock storage pool state test: 1
  passed. Storage policy admin tests: 21 passed. The GitHub Copilot review
  follow-up is merged in the same PR and planned at
  [20261210-01-stage-9-review-follow-up](20261210-01-stage-9-review-follow-up-db553372.plan.md).

## AIMetrics

```text
AIMetrics: [
    {
    "timestamp": "2026-12-09T16:35:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 100,
      "units": "%"
      }
    },
    {
    "interval": "2026-12-09T18:00:00/2026-12-09T20:00:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 10,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-09T18:35:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 90,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-10T10:20:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 5,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-10T10:51:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 5,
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
