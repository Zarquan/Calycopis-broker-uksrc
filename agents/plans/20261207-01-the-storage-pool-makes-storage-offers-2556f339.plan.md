<!-- 2556f339-b9a8-46b0-be71-b454743aba5f -->
---
todos:
  - id: "plan-records"
    content: "Record the Stage 5 merge and set this stage to in-progress in the parent plan when implementation starts"
    status: completed
  - id: "criteria"
    content: "Add the storage booking criteria, carrying the result, interval, sizes, class and offer limit"
    status: completed
  - id: "offer"
    content: "Add the storage offer interface and bean, carrying the pool and class"
    status: completed
  - id: "query"
    content: "Add the fixed-interval storage reservation query and its Spring query handler"
    status: completed
  - id: "pool-offers"
    content: "Add makeOffers to the storage pool and class-gate and stamp its offers"
    status: completed
  - id: "factory"
    content: "Add the storage offer factory and wire it and the query handler into both platforms"
    status: completed
  - id: "allocation-guard"
    content: "Scope the storage allocation guard's demand side to its pool"
    status: completed
  - id: "tests"
    content: "Add Java unit tests for the criteria, offer, query, pool offers and allocation guard"
    status: completed
  - id: "build"
    content: "Compile and run the Java unit tests"
    status: completed
  - id: "suites"
    content: "Run the Python docker and mock suites and the existing storage state tests"
    status: completed
  - id: "commit"
    content: "Commit through bin/agent-commit after approval, push the fork and open the pull request"
    status: pending
isProject: false
---
# Plan: The storage pool makes storage offers

Date: 2026-12-07
Scope: `Calycopis-broker` — the storage booking criteria, offer and query
classes, the storage pool’s `makeOffers`, the allocation guard’s pool-scoped
demand, the platform wiring, and the Java tests and Python allocation guard
tests. Offer generation, storage policies, pool ordering, the published schema
and the request path are untouched.
Issues: [uksrc/Calycopis-broker#78](https://github.com/uksrc/Calycopis-broker/issues/78)
— storage resource pools, stage 6; [#169](https://github.com/uksrc/Calycopis-broker/issues/169)
— booking across resource types; [#216](https://github.com/uksrc/Calycopis-broker/issues/216)
— the eventual generic resource pool abstraction.
Parent: [20261125-01-storage-resource-pools-and-booking-across-resource-types](20261125-01-storage-resource-pools-and-booking-across-resource-types-059e5e37.plan.md).
Builds on: [20261202-01-storage-reservations-join-their-pool-and-class](20261202-01-storage-reservations-join-their-pool-and-class-f0b4d184.plan.md),
implementation `bae53f5b`, merged as
[PR #238](https://github.com/uksrc/Calycopis-broker/pull/238) at `122105ff`.
Branch: `20261207-zrq-the-storage-pool-makes-storage-offers`, created from
`main` at `122105ff`.
Result: implemented and verified on the branch; no commit or pull request yet.

## Target

A storage pool can answer one booking question: does this pool have enough
allocated storage for the candidate reservation over the required storage
interval? It answers by calling `makeOffers(criteria, queryHandler)`, and each
offer carries the pool and storage class it came from.

The storage interval is fixed by the compute candidate, not searched. The query
checks every block the reservation would hold against the pool’s allocations
minus its live reservations. A pool offers only for its own storage class. A
volume pool returns no offers for bind criteria, and a bind pool returns no
offers for volume criteria.

The request path still builds storage reservations from validator results. This
stage adds the storage offer seam and proves it directly; it does not wire
storage offers into offer generation. Offer and session responses are unchanged.

## Where we are

Stage 5 is merged on `main` as PR #238 at `122105ff`; its implementation commit
is `bae53f5b`. The storage reservation entity now has a non-null `pool` foreign
key and a non-null `storageclass` column, the validator result carries both, and
the direct path resolves `default-volume` and `default-bind`.

The storage pool and allocation tiers already exist:

* `engine/entities/storage/pool/AbstractStorageResourcePool.java`,
  `AbstractStorageResourcePoolEntity.java`, `StorageClass.java` and the
  `simple/` tier.
* `StoragePoolBootstrap` seeds `default-volume` and `default-bind`, each with a
  fallback allocation, and `SimpleStorageResourcePoolEntityFactory` can select a
  pool by UUID, find one by name, list and create.
* `engine/entities/storage/allocation/` and
  `engine/functional/booking/storage/simple/SimpleStorageAllocationQuery.java`
  provide the allocation tier and the admin guard.

The storage gaps this stage closes are:

* There is no `SimpleStorageResourceCriteria` or criteria bean.
* There is no `SimpleStorageOffer`, `SimpleStorageOfferBean` or
  `SimpleStorageOfferFactory`.
* There is no storage reservation query or query handler. The only storage SQL
  is the allocation guard, which answers a different question.
* `AbstractStorageResourcePool` and its entity have no `makeOffers`.
* `SimpleStorageResourcePoolEntityFactory` has no enabled-pool selection; the
  priority and enabled fields already exist and are used in stage 7.
* The allocation guard’s demand side still counts every live storage reservation,
  because it predates the pool column. Stage 5 deliberately left that scope for
  this stage.

The compute precedent is:

* `engine/functional/booking/compute/simple/SimpleComputeResourceCriteria.java`
  and its bean.
* `SimpleComputeOffer.java`, `SimpleComputeOfferBean.java`,
  `SimpleComputeOfferFactory.java` and `SimpleComputeOfferFactoryImpl.java`.
* `SimpleComputeReservationQuery.java`, its query handler and the Spring handler.
* `SimpleComputeResourcePoolEntity.makeOffers`.
* `SimpleComputeResourcePoolOffersTest`, `SimpleComputeOfferFactoryTest`,
  `SimpleComputeOfferBeanTest` and `SimpleComputeReservationQueryTest`.

The last verified baseline is **143 Java tests**, **207 `docker any` tests**,
**201 `mock any` tests**, **3 docker storage pool state tests** and **1 mock
storage pool state test**.

## Design

### Criteria

`SimpleStorageResourceCriteria` describes one storage result being bid for:

```java
OfferSetRequestParserContext getRequestContext();
AbstractStorageReservationValidator.Result getResource();
int getOfferLimit();
Interval getStorageInterval();
StorageClass getStorageClass();
Long getMinSize();
Long getMaxSize();
```

Default accessors delegate to the request for the owner and the requested start
interval, so a stage 7 policy can inspect the request without seeing the query:

```java
IdentityEntity getOwner();
Interval getStartInterval();
```

`SimpleStorageResourceCriteriaBean` reads the requested size from an
`IvoaSimpleStorageResource`, using the same defaults as
`SimpleStorageReservationEntity` (`1 GiB` when no size is supplied, `max = min`
when only a minimum is supplied, and `max = min` when the maximum is below the
minimum). Bind and volume templates that are not simple storage results get the
same broker default.

The bean rejects a null request context, a null result, a null storage interval,
or a null storage class. Those are programming errors, not reasons to return a
quiet empty offer set. A missing size uses the same default as the storage
reservation entity.

### Offer

`SimpleStorageOffer` extends `AbstractResourceOffer` and adds:

```java
Long getMinSize();
Long getMaxSize();
AbstractStorageResourcePoolEntity getPool();
StorageClass getStorageClass();
```

`SimpleStorageOfferBean` carries the offer name, start interval, duration, sizes,
pool and class. Its `create(ResultSet, rowNumber)` maps the query’s `OfferStart`,
`OfferDuration`, `MinSize` and `MaxSize` columns to a raw offer with no pool or
class. Its `withPoolAndClass(offer, pool)` copies the offer, stamps the pool and
derives the class from the pool, and rejects a pool whose class does not match an
offer that already has one.

The offer interval is the required storage interval, not a block-rounded
window. The query uses whole blocks for capacity, but the offer preserves the
exact interval the candidate needs.

### Storage reservation query

`SimpleStorageReservationQuery` mirrors the compute query’s block arithmetic but
does not search for alternative start times. It has a `DATABASE_QUERY` and a
`build(criteria, poolUuid)` method, and reuses
`SimpleStorageAllocationQuery.BLOCK_STEP_SECONDS`.

The query is built from these named pieces:

* `ReservedBlocks`: one row per live storage reservation made from the pool,
  covering the hull of its preparing, available and releasing windows. The used
  size is `COALESCE(maxofferedsize, maxrequestedsize)`.
* `PoolAllocations`: the allocations of the pool being booked, kept as time
  windows so an allocation with no end covers every later block.
* `RequestedBlocks`: the whole blocks touched by `criteria.getStorageInterval()`,
  from the floor of the start to the ceiling of the end.
* `FreeBlocks`: per requested block, the sum of covering allocations minus the
  sum of covering reservations.

The query returns one offer when the smallest free-storage value across every
requested block is at least the criteria’s maximum size, and no row otherwise.
It selects the exact offer start and duration from the criteria, the validated
minimum and maximum size, and applies `LIMIT :querylimit`. The class does not
appear in the SQL: the pool identifier already fixes the class.

The query handler is `SimpleStorageReservationQueryHandler`, with the same
`query(String)` / `query(String, Map)` shape as the compute handler.
`SpringSimpleStorageReservationQueryHandlerImpl` extends
`SpringAbstractQueryHandler<SimpleStorageOffer>` and maps rows with
`SimpleStorageOfferBean.create`.

### Pool seam

`AbstractStorageResourcePool` and `AbstractStorageResourcePoolEntity` gain:

```java
Iterable<SimpleStorageOffer> makeOffers(
    SimpleStorageResourceCriteria criteria,
    SimpleStorageReservationQueryHandler queryHandler
    );
```

`makeOffers`:

* returns an empty list when the criteria’s class does not match the pool’s
  class;
* returns an empty list when the offer limit is zero or negative;
* builds the storage query with this pool’s UUID;
* runs it through the query handler;
* stamps every returned offer with this pool and its class;
* returns at most the criteria’s offer limit.

Policies and enabled/priority selection stay out of the seam in this stage. They
are stage 7 concerns.

### Offer factory and platform wiring

`SimpleStorageOfferFactory` extends `FactoryBase` and exposes:

```java
Iterable<SimpleStorageOffer> generate(
    SimpleStorageResourceCriteria criteria,
    SimpleStorageResourcePoolEntity pool,
    ProfilingTarget target
    );
```

`SimpleStorageOfferFactoryImpl` records one profiling entry, delegates to the
pool’s `makeOffers`, and returns the offers. It does not select pools or wire
itself into offer generation. `SpringSimpleStorageOfferFactoryImpl` is the
Spring-managed subclass.

`Platform` gains accessors for the storage offer factory and the storage query
handler. `DockerPlatformImpl` constructs the Spring query handler and the offer
factory with the JDBC template and profiling factory. `MockPlatformImpl`
autowires the Spring query handler and offer factory. Neither platform calls the
factory from the request path.

### Allocation guard

`SimpleStorageAllocationQuery.DATABASE_QUERY` gains the pool predicate on its
`ReservedBlocks` demand side:

```sql
AND AbstractStorageReservations.pool = :pool
```

This is the deferred stage 5 change. The guard’s supply side is already scoped
to the pool; the demand side now matches it. The comment that says reservations
do not carry a pool is removed. The query keeps its no-class predicate: the pool
already fixes the class in the admin path.

### Tests

* `SimpleStorageResourceCriteriaBeanTest` — size defaults, the null-result,
  null-interval and null-class failures, and delegation of the owner and
  requested start interval to the request context.
* `SimpleStorageOfferBeanTest` — the raw offer keeps its interval and sizes,
  `withPoolAndClass` stamps the pool and class, and an existing class that does
  not match the pool is rejected.
* `SimpleStorageReservationQueryTest` — SQL-shape assertions for the pool-scoped
  demand and supply, live phases, offered-size preference, fixed interval,
  maximum-size check, query limit and the absence of a class predicate.
* `SimpleStorageResourcePoolOffersTest` — direct `makeOffers` on a volume pool
  and a bind pool, class mismatch, limit, query scope, and pool/class stamping.
* `SimpleStorageOfferFactoryTest` — the factory delegates to the pool, records
  one profiling entry, and does not change the offers.
* `SimpleStorageAllocationQueryTest` — updated to assert the new demand-side
  pool predicate alongside the existing supply, block and class assertions.
* `tests/python/any/test_admin_storage_allocations.py` — the guard tests now use
  the seeded default pool, whose live storage reservation the guard must count,
  and clean up the temporary allocations they add.

## Changes

1. Add `SimpleStorageResourceCriteria.java`,
   `SimpleStorageResourceCriteriaBean.java`.
2. Add `SimpleStorageOffer.java`, `SimpleStorageOfferBean.java`.
3. Add `SimpleStorageReservationQuery.java`,
   `SimpleStorageReservationQueryHandler.java`.
4. Add `SpringSimpleStorageReservationQueryHandlerImpl.java`.
5. Add `SimpleStorageOfferFactory.java`, `SimpleStorageOfferFactoryImpl.java`
   and `SpringSimpleStorageOfferFactoryImpl.java`.
6. Add `makeOffers` to `AbstractStorageResourcePool` and
   `AbstractStorageResourcePoolEntity`.
7. Add the storage offer factory and query handler accessors to `Platform`,
   `DockerPlatformImpl` and `MockPlatformImpl`, and wire their construction.
8. Add the pool predicate to `SimpleStorageAllocationQuery`.
9. Add the Java tests listed under **Tests**, and update the Python allocation
   guard tests to use the seeded default pool, so they exercise a pool that
   actually holds the live storage reservation.
10. When implementation starts, record the Stage 5 merge and this stage in the
    parent plan.

## Acceptance

* A unit test calls `makeOffers` directly on a volume pool and a bind pool and
  shows each pool’s offers depend only on its own allocations and reservations.
* A volume pool returns no offers for bind criteria, and a bind pool returns no
  offers for volume criteria.
* A pool returns no more than the criteria’s offer limit.
* An offer’s interval, sizes, pool and class match the criteria and the pool.
* The storage query scopes both allocations and reservations to the pool, uses
  the live session phases, prefers the offered size, and requires the maximum
  size to fit every requested block.
* The allocation guard now counts only reservations made from the pool it is
  checking, and the Python guard tests assert that pool-scoped behaviour.
* The request path, offer generation, OpenAPI schema and webapp responses are
  unchanged. Both Python suites pass.
* Java compile and unit tests pass.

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

Run the Java tests for the new classes directly:

```bash
./mvnw -o -B \
    -Dmaven.repo.local="${CALYCOPIS_SCRATCH:?}/m2/repository" \
    -Dtest=SimpleStorageResourceCriteriaBeanTest,SimpleStorageOfferBeanTest,SimpleStorageReservationQueryTest,SimpleStorageResourcePoolOffersTest,SimpleStorageOfferFactoryTest,SimpleStorageAllocationQueryTest \
    test
```

Run the Python suites against a docker-profile broker and then a mock-profile
broker, as in stage 5:

```bash
pytest -v docker any
pytest -v mock any
```

Also run the existing storage state tests against the matching broker:

```bash
pytest -v states/test_storage_reservation_pool.py
pytest -v states/test_storage_reservation_pool_mock.py
```

Report the counts. The baseline before this stage was 143 Java tests, 207
`docker any`, 201 `mock any`, 3 docker storage pool state tests and 1 mock
storage pool state test. The verified result is **169 Java tests**, **207
`docker any`**, **201 `mock any`**, **3 docker storage pool state tests** and
**1 mock storage pool state test**. The Python allocation guard tests were
updated without changing the suite count.

Confirm the change set does not touch the out-of-scope paths:

```bash
git diff --stat main
git diff --exit-code main -- \
  openapi \
  java/src/main/resources \
  java/src/main/java/net/ivoa/calycopis/broker/engine/functional/booking/compute \
  java/src/main/java/net/ivoa/calycopis/broker/spring/webapp
```

## Out of scope

* Wiring storage offers into offer generation or the request path; stage 8.
* Storage pool policies, enabled/priority selection, ordering or admin endpoints;
  stage 7.
* A storage offer in an offer-set response, a session response or the OpenAPI
  schema.
* A start-time search for storage offers. The interval is fixed by the compute
  candidate.
* Bind-specific pool behaviour beyond the class gate.
* Storage metrics, the generic resource pool abstraction and a published SPI.
* A migration or backfill for existing storage reservations.

## Risks

* The storage query and the allocation guard must agree on hull rounding, block
  boundaries, the offered-size preference and the live phases. Reuse the same
  arithmetic and assert the SQL shape in tests.
* Scoping the guard’s demand side to one pool changes its result only for data
  that could not have existed correctly before the pool column. Re-run the admin
  storage allocation tests and both storage state tests; the Python guard tests
  now use the default pool so a live reservation is actually in the pool being
  checked.
* A missing interval, class or size must fail loudly in the criteria bean rather
  than producing a misleading empty offer.
* Keep the factory out of the request path. It exists for stage 8 and for direct
  tests, so an unused Spring bean must not change offer generation.
* A pool with no allocations supplies nothing; the default pools always get a
  bootstrap allocation, but the query must not invent one.

## Commit

Proposed commit message, subject to explicit approval of the exact change set:

```text
The storage pool makes storage offers

- add storage booking criteria, offers, query and query handler
- make storage pool offers over a fixed storage interval
- scope the allocation guard's demand to its pool
- wire the storage offer factory into both platforms
- add Java unit tests for offers, class gating and query scope
- update the storage allocation guard tests for pool-scoped demand
```

Commit with `bin/agent-commit` only after the exact change set and message are
approved. Push the branch to the fork and open a pull request against
`uksrc/Calycopis-broker` using the upstream token.

## Status

status: in-progress
details: Implementation is complete and verified on 2026-12-07 on branch
  `20261207-zrq-the-storage-pool-makes-storage-offers` from `main` at
  `122105ff`. Stage 5 was implemented as `bae53f5b` and merged as
  [PR #238](https://github.com/uksrc/Calycopis-broker/pull/238) at `122105ff`.
  The storage criteria, offer, query, pool seam, allocation guard, platform
  wiring, Java tests and Python guard-test update are implemented. Java:
  169 tests passed. Docker: 207 passed. Mock: 201 passed. Docker storage pool
  state tests: 3 passed. Mock storage pool state test: 1 passed. No commit or
  pull request yet.

## AIMetrics

```text
AIMetrics: [
    {
    "timestamp": "2026-12-07T15:23:29",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 100,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-07T15:37:30",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 1,
      "units": "%"
      }
    },
    {
    "interval": "2026-12-07T15:40:00/2026-12-07T16:25:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 10,
      "units": "%"
      }
    }
  ]
```
