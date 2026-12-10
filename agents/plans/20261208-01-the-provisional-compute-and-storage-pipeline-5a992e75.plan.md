<!-- 5a992e75-a1f6-4b54-925a-4823124ac98b -->
---
todos:
  - id: "plan-records"
    content: "Record the Stage 7 merge and set this stage to in-progress in the parent plan when implementation starts"
    status: completed
  - id: "pipeline-split"
    content: "Split the offer-set create/stageTwo path into provisional compute, provisional storage and confirmation steps"
    status: completed
  - id: "compute-provisional"
    content: "Generate compute offers and commit candidate sessions and compute reservations under the compute transaction"
    status: completed
  - id: "storage-window"
    content: "Derive and validate the storage reservation window from the compute candidate and data resources"
    status: completed
  - id: "storage-reservation-offer"
    content: "Create storage reservations from storage offers, carrying the offer pool, class, size and window"
    status: completed
  - id: "storage-provisional"
    content: "Book each storage result against enabled pools of its class under the storage transaction"
    status: completed
  - id: "candidate-rejection"
    content: "Reject candidates whose storage, data or ordering cannot be satisfied and record the reasons"
    status: completed
  - id: "confirmation"
    content: "Confirm complete candidate sets in a separate transaction, sort, cap and reject unselected sessions"
    status: completed
  - id: "direct-path"
    content: "Keep direct execution on the same pipeline with one candidate"
    status: completed
  - id: "tests"
    content: "Add Java pipeline, transaction and storage-from-offer tests plus Python end-to-end tests"
    status: completed
  - id: "build"
    content: "Compile and run the Java unit tests"
    status: completed
  - id: "suites"
    content: "Run the Python docker and mock suites, the new pipeline state tests and the existing state tests"
    status: completed
  - id: "commit"
    content: "Commit through bin/agent-commit after approval, push the fork and open the pull request"
    status: pending
isProject: false
---
# Plan: The provisional compute-and-storage pipeline

Date: 2026-12-08
Scope: `Calycopis-broker` — the offer-set pipeline, provisional compute
candidates, provisional storage booking, offer-derived storage reservations,
candidate matching and rejection, confirmation, the direct path, and the Java
and Python tests. Accept-time re-validation, historical cleanup, storage metrics,
the generic resource abstraction and the published schema are untouched.
Issues: [uksrc/Calycopis-broker#78](https://github.com/uksrc/Calycopis-broker/issues/78)
— storage resource pools; [#169](https://github.com/uksrc/Calycopis-broker/issues/169)
— booking across resource types; [#216](https://github.com/uksrc/Calycopis-broker/issues/216)
— the eventual generic resource pool abstraction.
Parent: [20261125-01-storage-resource-pools-and-booking-across-resource-types](20261125-01-storage-resource-pools-and-booking-across-resource-types-059e5e37.plan.md).
Builds on: [20261207-02-several-storage-pools-each-with-its-own-policy](20261207-02-several-storage-pools-each-with-its-own-policy-f7c0767b.plan.md),
implementation `6fecbc30`, merged as
[PR #241](https://github.com/uksrc/Calycopis-broker/pull/241) at `2916a7c0`.
Branch: `20261208-zrq-the-provisional-compute-and-storage-pipeline`, created
from `main` at `2916a7c0`.
Result: implemented and verified; awaiting commit approval.

## Target

The request path books compute and storage as a class-aware staged pipeline:

1. create the offer-set row;
2. generate provisional compute offers and commit their candidate sessions;
3. book every storage result for each candidate against enabled pools of its
   class, creating storage reservations from storage offers;
4. match storage, data and compute timing and reject candidates that cannot be
   completed;
5. confirm the complete candidate sets in a separate transaction, sort them by
   compute start, cap them at the request limit, reject unselected sessions and
   save the final offer set.

The compute-only path still produces the same offer count, start times and
sizes as today. The response shape and the OpenAPI schema stay unchanged: a
storage reservation is still a storage resource, now with an offer-derived pool,
class, size and window.

## Where we are

Stage 7 is merged on `main` as PR #241 at `2916a7c0`; its implementation commit is
`6fecbc30`. Storage pools now have enabled ordering, priority and policy routing,
and the storage offer seam accepts a fixed storage interval. The storage
allocation guard counts only reservations made from the pool it checks.

The current request path is still the single-stage path:

* `OfferSetEntityFactoryImpl.create` saves the offer set, then runs
  `OfferSetRequestParser.stageTwo` inside one
  `BookingTransactionHandler.book(compute kind, ...)` transaction.
* `stageTwo` generates compute offers, creates a session for each offer, builds
  the executable, compute reservation, storage reservations, data resources,
  volume mounts, costs, metrics and expiry request, and sets the offer-set
  result.
* Storage reservations are built directly from validator results. Their entity
  constructor derives the window from the compute reservation and the data
  preparation durations, and the direct factory resolves the default pool.
* `BookingTransactionHandler` runs one supplier in one transaction and takes a
  PostgreSQL advisory lock on the resource-type string.
* The storage offer factory is per pool, and
  `SimpleStorageResourcePoolEntityFactory.listEnabled(StorageClass)` returns
  enabled pools of one class in priority, name and UUID order.

The gaps this stage closes are:

* No provisional compute step that commits candidates before storage is booked.
* No storage transaction that keeps the compute step outside its lock.
* No offer-derived storage reservation factory or entity constructor.
* No pipeline step that asks enabled storage pools for each storage result and
  creates a reservation from the first offer.
* No candidate rejection path for a storage result without an offer, a class
  without an enabled pool, or a data/storage/compute ordering mismatch.
* No confirmation transaction that sorts, caps and rejects unselected sessions.
* No direct-path coverage through the pipeline.
* No transaction-boundary or end-to-end storage booking tests.

The last verified baseline is **185 Java tests**, **228 `docker any`**, **222
`mock any`**, **3 docker storage pool state tests** and **1 mock storage pool
state test**.

## Design

### Pipeline shape

Move the offer-building logic out of `OfferSetRequestParser.stageTwo` into an
explicit pipeline object:

* `OfferSetBookingPipeline` — interface in
  `engine/entities/offerset/` with `create`/`run` taking the offer set, parser
  context and request limit.
* `OfferSetBookingPipelineImpl` — engine implementation. It owns the three
  stages and the candidate list, and uses the platform, the repository, the
  profiling factory and the booking transaction handler.
* `OfferSetEntityFactoryImpl.create` keeps the offer-set row creation and the
  repository save, then delegates the provisional stages and confirmation to
  the pipeline.
* `OfferSetRequestParser.stageTwo` is removed or left as a thin compatibility
  delegate; the pipeline, not the parser, owns the ordering and transaction
  boundaries.

A provisional candidate is an in-memory record held by the pipeline:

```text
Candidate:
  SimpleExecutionSessionEntity session
  SimpleComputeOffer computeOffer
  boolean complete
  List<Message> reasons
```

The session and its reservations are persisted by the stage that creates them.
The candidate record is not a JPA entity.

### Compute provisional step

Run under:

```java
bookingTransactionHandler.book(
    SimpleComputeReservation.KIND_DISCRIMINATOR.toString(),
    () -> provisionalCompute(...)
    );
```

Inside that transaction:

1. call `platform.getComputeOfferFactory().generate(context, limit, offerSet)`;
2. claim the computed pool messages into the offer set, as today;
3. for each compute offer:
   * create a session through
     `platform.getExecutionSessionEntityFactory().create(offerSet, context,
     offer)`;
   * build the executable from the executable validator result;
   * build the compute reservation from the compute validator result and the
     offer;
   * create the expiry processing request for the provisional session;
   * save the session and let the compute entity factory save its reservation;
   * add the candidate to the pipeline list.
4. return the candidate list.

The compute step does not create storage, data or volume mounts. It commits the
candidate sessions and compute reservations, so the storage step can see them
and so a concurrent request sees the provisional compute capacity.

Costs and metrics are populated after the compute reservation exists; the
pipeline may do this in the compute step or in the storage step, but it must
run once per candidate. This plan places it in the compute step because it
depends only on the compute reservation and the request context.

### Storage window

Extract the existing hull calculation into a reusable value:

`StorageReservationWindow` in `engine/entities/storage/`:

```text
prepareStart
availableStart
availableEnd
releaseStart
releaseEnd
```

`StorageReservationWindow.of(compute, storageResult)` uses:

* the compute reservation's prepare start;
* the maximum prepare duration among the storage result's data resources;
* the compute available start and duration;
* the storage prepare duration from the validator result;
* the compute release start and duration;
* the storage release duration from the validator result.

The storage offer interval is the whole window, `prepareStart` to `releaseEnd`,
not just the available window. The entity's direct-path constructor and the
storage criteria use the same helper so their windows cannot drift.

Before accepting a storage offer, the pipeline checks:

* the offer interval covers the whole window;
* storage is available before the earliest data preparation needs it;
* data can be prepared and available before compute starts;
* storage remains held through compute release;
* the offer's class matches the result's class and its pool.

A mismatch rejects the candidate and records a reason.

### Storage reservation from an offer

Add an offer-based creation path beside the direct path:

```java
AbstractStorageReservationEntity create(
    SimpleExecutionSessionEntity session,
    AbstractStorageReservationValidator.Result result,
    SimpleStorageOffer offer
    );
```

Implement it on the abstract factory and the concrete Docker bind, Docker volume
and mock factories. The entity constructors gain the same overload:

* `AbstractStorageReservationEntity(session, result, offer)` uses the offer's
  pool and class, validates the class against the pool, and uses the offer's
  interval for the reservation window.
* `SimpleStorageReservationEntity(session, result, offer)` keeps the requested
  sizes from the validator result and records the offered sizes from the offer.
* The Docker bind entity also takes its host path as today.

The direct constructor remains `(session, result)` and keeps resolving the
default pool. Both paths share validation for pool/class and size/window
consistency.

`AbstractEntityRepository` gains a `flush()` method, with the Spring wrapper
forwarding to `JpaRepository.flush()`. The storage step creates one reservation,
saves it and flushes before it asks the next storage pool or creates the next
storage reservation for the same candidate, so a candidate cannot book its own
capacity twice.

### Storage provisional step

Run under:

```java
bookingTransactionHandler.book(
    SimpleStorageReservation.KIND_DISCRIMINATOR.toString(),
    () -> provisionalStorage(...)
    );
```

For each candidate that has a compute reservation:

1. For each storage validator result:
   * compile a `SimpleStorageResourceCriteria` with the request context, the
     result, an offer limit of one, the window from
     `StorageReservationWindow`, the result's class and its sizes.
   * get the enabled pools of that class from
     `SimpleStorageResourcePoolEntityFactory.listEnabled(class)`.
   * ask them in order through the storage offer factory.
   * use the first offer returned.
   * create the storage reservation from the offer through the offer-based
     factory method, then flush it.
   * if no enabled pool exists, record a reason naming the class and reject the
     candidate.
   * if pools exist but none offer, record a capacity/policy reason and reject
     the candidate.
2. After all storage results for a candidate succeed, build the data resources
   and volume mounts for that candidate. Data entities depend on the storage
   reservation's available start; volume mounts depend on the compute and
   storage reservations.
3. If any storage, data or volume build fails, reject the candidate and record
   the reason.
4. Save the candidate session and its reservations.

A rejected candidate's session is set to `REJECTED` and saved. Its compute and
storage reservations remain in the database for diagnostics but are not live
because the booking queries filter on the session phase. The candidate is not
eligible for confirmation.

If there are no storage results at all, skip the storage step entirely. A
compute-only request never enters the storage transaction.

### Matching and messages

The pipeline records reasons on the request context and on the candidate
session:

* `urn:no-enabled-storage-pool` — no enabled pool for the storage class;
* `urn:storage-capacity-unavailable` — pools of the class exist but none has a
  free block for the required window;
* `urn:storage-window-mismatch` — the offer does not cover the required window;
* `urn:data-prepare-scheduling` — data cannot be ready before it is needed;
* `urn:storage-prepare-scheduling` — storage cannot be ready before it is
  needed;
* `urn:storage-release-scheduling` — storage cannot be held long enough.

A pool's own policy messages are preserved. If a pool declines, its messages are
already on the request context from the Stage 7 policy seam. The pipeline adds
one candidate-level reason only when no pool can offer.

The offer set claims all context messages after the stages run, so the final
response carries the reasons for a rejected candidate.

### Confirmation

Confirmation runs in a separate transaction, not inside either provisional
transaction. Use a distinct transaction key, for example:

```text
urn:calycopis:offerset-confirmation
```

The key is a transaction label, not a reservation kind; it is not shared with
the compute or storage keys, so it takes no contention lock with them.

Inside confirmation:

1. filter candidates whose session is live and whose storage, data and volume
   builds are complete;
2. sort them by compute offer start, then name and UUID for determinism;
3. compute the effective limit: the requested `offerCount` when positive,
   otherwise the compute query's default limit;
4. keep the first complete candidates up to the limit;
5. set every unselected candidate's session to `REJECTED` and save it;
6. set the offer set result to `YES` when at least one candidate is selected,
   otherwise `NO`;
7. claim the context messages and save the offer set.

A candidate rejected during storage is never selected. A compute-only request
with no storage results goes straight from the compute step to confirmation and
keeps its existing offer count, ordering and sizes.

### Direct path

`OfferSetEntityFactoryImpl.direct` continues to call the offer-set pipeline with
an effective limit of one. The pipeline creates one compute candidate, books
its storage, confirms it, and the direct method marks the first confirmed offer
`ACCEPTED` and schedules its prepare request, as today. If the pipeline returns
no offer, direct returns the existing failed session with the request messages.

### Transaction boundaries

The transaction handler is called exactly three times for a request with both
resource types:

1. compute kind — provisional compute;
2. storage kind — provisional storage;
3. confirmation key — confirmation.

No compute transaction contains the storage step, no storage transaction
contains the compute step, and confirmation does not run inside either. The
storage transaction flushes after each storage reservation so the next storage
query sees the candidate's own reservation.

## Changes

1. Add `OfferSetBookingPipeline` and its implementation; move the create and
   stage-two orchestration into the pipeline.
2. Add the provisional compute step and candidate record.
3. Add `StorageReservationWindow` and use it in the storage criteria and the
   storage reservation entity.
4. Add the offer-based storage reservation factory methods and entity
   constructors; add repository `flush()`.
5. Add the provisional storage step, pool selection, first-offer booking,
   flush, data/volume build and candidate rejection.
6. Add matching checks and reason messages.
7. Add the confirmation transaction, ordering, cap, rejection and offer-set
   result.
8. Keep the direct path on the pipeline.
9. Add the Java and Python tests listed under **Tests**.
10. When implementation starts, record the Stage 7 merge and this stage in the
    parent plan.

## Acceptance

* A request with compute and storage returns offers whose storage reservations
  each carry a pool, a class, a size and a window ordered against the compute
  and data reservations.
* A request with both `file://` and `http(s)` data gets one bind reservation and
  one volume reservation, each attributed to a matching pool.
* Storage capacity is enforced per pool: a request whose maximum storage size
  does not fit is dropped, and the response carries the reason.
* A storage result with no enabled pool of its class is dropped with a message
  naming the class.
* A candidate that cannot book one of several storage resources is dropped and
  no live storage reservation remains for it.
* Auto-created storage for a data resource and bind-mount/volume storage are
  booked by the same pipeline.
* Compute and storage provisional steps call the transaction handler separately,
  and confirmation uses a further separate transaction.
* Concurrent storage requests cannot over-commit; the existing compute race
  test still passes.
* Compute-only offer counts, start times and sizes are unchanged.
* The direct path still returns an accepted session with its storage booked.
* Offer and session response shapes, the OpenAPI schema and the published
  storage query are unchanged.
* Java compile and unit tests pass; both Python suites and the storage state
  tests pass.

## Tests

### Java

* `OfferSetEntityFactoryPipelineTest` — a recording transaction handler sees
  the compute and confirmation keys for a compute-only request, and the compute,
  storage and confirmation keys when storage is present; no call nests inside
  another.
* `StorageReservationWindowTest` — the window starts at the storage prepare
  start, uses the maximum data prepare duration, ends after compute release and
  matches the direct entity calculation.
* Existing compute offer, storage offer, policy, entity and transaction unit
  tests still pass.

### Python

* New `tests/python/states/test_provisional_storage_pipeline.py` using the
  database helpers:
  * `http(s)` and `file://` data produce volume and bind reservations with the
    expected pools, classes, sizes and windows;
  * an enabled volume pool without an allocation cannot book, and the response
    carries `urn:storage-capacity-unavailable`;
  * a storage class with no enabled pool is dropped with
    `urn:no-enabled-storage-pool`;
  * a request with both data classes where the bind class has no enabled pool
    rejects the candidate and leaves no live storage reservation;
  * the direct path with both data classes returns an accepted session and
    books the same two reservations.
* Existing `tests/python/any` response and session tests still pass.
* Existing storage reservation pool state tests still pass.
* Existing atomicity race test still passes.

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
    -Dtest=OfferSetEntityFactoryPipelineTest,StorageReservationWindowTest \
    test
```

Run the Python suites against a docker-profile broker and then a mock-profile
broker:

```bash
pytest -v docker any
pytest -v mock any
```

Run the new pipeline state tests and the existing storage state tests against the
matching broker:

```bash
pytest -v states/test_provisional_storage_pipeline.py
pytest -v states/test_storage_reservation_pool.py
pytest -v states/test_storage_reservation_pool_mock.py
```

Report the counts and the exact broker profiles. The baseline before this stage
is **185 Java tests**, **228 `docker any`**, **222 `mock any`**, **3 docker
storage pool state tests** and **1 mock storage pool state test**. The Java and
Python counts rise by the new pipeline tests; the existing state tests must keep
their counts and pass.

Confirm the request-path and schema surfaces that should not change:

```bash
git diff --stat main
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

* Accept-time re-validation, historical clean-up and expiry hardening; stage 9.
* Storage metrics, the generic resource pool abstraction and a published SPI;
  stage 10.
* Changes to the compute or storage booking query logic, other than using the
  existing query through the pipeline.
* Storage policies, pool ordering and admin endpoints; already stage 7.
* A migration or backfill; Hibernate recreates the schema on broker restart.
* Changes to the OpenAPI schema or the response shape.

## Risks

* This is the transaction and lifecycle centre of the plan. Keep the lock order
  compute then storage, and never nest one inside the other. Confirmation is a
  third transaction, not a nested one.
* Flush each storage reservation before asking the next storage resource or
  pool, so a candidate cannot over-commit itself.
* Reject candidates on every failure path, including no pool, no capacity, a
  window mismatch, a data/volume build failure and an ordering mismatch. Set
  the session phase to `REJECTED` before continuing.
* Keep compute-only requests exactly as today: one compute provisional step,
  no storage transaction, same offer count, start times and sizes.
* Preserve the direct path's accepted session and prepare request.
* Keep the storage window calculation in one place. The entity, criteria and
  checks must not derive different hulls.
* Pool decline messages may be informational if another pool accepts. Keep one
  candidate-level reason only when no pool offers.
* The storage reservation factory now has two creation paths. Both must validate
  pool/class and keep the requested/offered size distinction.

## Commit

Proposed commit message, subject to explicit approval of the exact change set:

```text
Book compute and storage as a provisional pipeline

- split offer generation into provisional compute, provisional storage and confirmation
- derive each storage interval and book a matching storage offer
- create storage reservations from offers and flush between storage resources
- reject candidates when storage, data or ordering cannot be satisfied
- confirm complete candidate sets in a separate transaction
- add pipeline, transaction and end-to-end storage booking tests
```

Commit with `bin/agent-commit` only after the exact change set and message are
approved. Push the branch to the fork and open a pull request against
`uksrc/Calycopis-broker` using the upstream token.

## Status

status: completed
details: Implemented on 2026-12-09 on branch
  `20261208-zrq-the-provisional-compute-and-storage-pipeline`, commit
  `f1549935`, and merged on `main` as
  [PR #245](https://github.com/uksrc/Calycopis-broker/pull/245) at `817181fe`.
  Java: 189 tests passed. Docker: 228 passed. Mock: 222 passed. Docker storage
  state tests: 7 passed. Mock storage pool state test: 1 passed. Storage policy
  admin tests: 21 passed. Debug timing for rejected-offer filtering references
  issue #244.

## AIMetrics

```text
AIMetrics: [
    {
    "timestamp": "2026-12-08T17:28:22",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 100,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-09T06:43:20",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 1,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-09T07:35:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 90,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-09T16:35:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 10,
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
    }]
```
