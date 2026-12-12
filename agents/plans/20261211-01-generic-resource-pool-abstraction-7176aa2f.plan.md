<!-- 7176aa2f-1141-41a8-a17c-35b43deb9d0f -->
---
todos:
  - id: "plan-records"
    content: "Record the Stage 9 merge and link this plan from the parent plan"
    status: completed
  - id: "pool-base"
    content: "Add the generic resource pool interface and shared entity base"
    status: completed
  - id: "allocation-base"
    content: "Add the generic allocation interface and shared allocation entity base"
    status: completed
  - id: "criteria-policy"
    content: "Share criteria, policy result, policy messages and policy interface"
    status: completed
  - id: "booking-grid"
    content: "Extract the block-grid and hull arithmetic shared by booking and allocation guards"
    status: completed
  - id: "admin-common"
    content: "Share the common admin validation and response-field shapes without changing endpoints"
    status: completed
  - id: "refactor"
    content: "Refactor compute and storage pools, allocations and policies onto the shared pieces"
    status: completed
  - id: "java-tests"
    content: "Add equivalence tests for pools, allocations, policies and the makeOffers seam"
    status: completed
  - id: "suites"
    content: "Run the Java, Docker, mock and state suites and compare offers and admin fields"
    status: completed
  - id: "commit"
    content: "Commit through bin/agent-commit after approval, push the fork and open the pull request"
    status: pending
isProject: false
---
# Plan: Generic resource pool abstraction

Date: 2026-12-11
Scope: `Calycopis-broker` — sharing the pool, allocation, policy and admin shapes
between compute and storage, while preserving the external API, configuration
keys, pool kind URIs and the current offer behaviour. The generic abstraction
stays internal; no pool SPI is published.
Issues: [uksrc/Calycopis-broker#216](https://github.com/uksrc/Calycopis-broker/issues/216)
— generic resource pool abstraction; [#169](https://github.com/uksrc/Calycopis-broker/issues/169)
— booking across resource types; [#78](https://github.com/uksrc/Calycopis-broker/issues/78)
— storage resource pools.
Parent: [20261125-01-storage-resource-pools-and-booking-across-resource-types](20261125-01-storage-resource-pools-and-booking-across-resource-types-059e5e37.plan.md).
Builds on: [20261209-01-confirmation-release-and-concurrency-hardening](20261209-01-confirmation-release-and-concurrency-hardening-88f89cce.plan.md),
commits `8618a3f5` and `bdc296b0`, merged as
[PR #246](https://github.com/uksrc/Calycopis-broker/pull/246) at `37ccd6f8`.
Branch: `20261211-zrq-generic-resource-pool-abstraction`, created from `main`
at `37ccd6f8`.
Result: implemented and verified; awaiting commit approval.

## Target

Compute and storage pools share one internal abstraction after both have
exercised the same shape, with no external change:

* one resource pool root interface and one shared entity base for name,
  description, priority, enabled and live reservations;
* one allocation root interface and one shared entity base for the pool
  relation, start and end, with the dimension columns remaining concrete;
* one criteria view, one policy result and one policy interface that are
  independent of the resource type;
* one block-grid and hull arithmetic shared by compute and storage booking and
  allocation guards, while the SQL remains type-specific;
* shared admin validation and response-field shapes, while the endpoints and
  JSON fields stay exactly as they are;
* `makeOffers` remains the pool seam and the pipeline does not change.

## Answers to the #216 questions

### 1. Pool root shape

The shared shape is:

```text
AbstractResourcePool
  Component
  priority, enabled
  live reservations

AbstractResourcePoolEntity
  @MappedSuperclass
  priority, enabled
```

The shared entity base is a **mapped superclass**, not a new root table. Compute
and storage keep their existing root tables and joined inheritance. This shares
the fields and behaviour without changing the database schema or introducing a
generic pool table that would need a type discriminator.

The compute and storage pool interfaces extend `AbstractResourcePool`. The
storage interface adds `getStorageClass` and `makeOffers`; the compute interface
adds `makeOffers`. Both remain the concrete pool seams.

### 2. Common versus type-specific admin surface

Common:

* pool name, description, priority and enabled;
* allocation pool, start and end;
* policy kind, name and the common creation fields;
* validation of names, windows, priorities and enabled flags;
* response fields common to both families.

Type-specific:

* compute allocation cores and memory;
* storage allocation size;
* storage pool class;
* compute and storage policy kinds and their dimensions;
* the concrete request/response records and endpoint paths.

The existing records remain the wire types and keep their JSON fields. They
implement shared response-field interfaces, and the controllers call shared
validation helpers. Endpoints stay `/admin/pools/compute`,
`/admin/pools/storage`, `/admin/allocations/compute`,
`/admin/allocations/storage`, `/admin/policies/compute` and
`/admin/policies/storage`.

### 3. Shared capacity query versus shared arithmetic

Keep the compute and storage SQL distinct. They select different tables, sum
different dimension columns and join different reservation tables.

Share:

* the 60-second block step;
* the live-session phase set;
* the floor and ceiling block arithmetic;
* the reservation hull (least prepare/available/release start, greatest
  prepare/available/release end, rounded out to whole blocks);
* the allocation coverage test for a block;
* the guard result shape, a count of over-committed blocks.

Add one `BookingBlockGrid` utility for the Java arithmetic and one
`ResourceAllocationQuery` constants interface for the shared phase set and block
step. The concrete SQL strings keep their own dimension and table names.

### 4. Resource-type-independent policy

Share:

* `ResourceCriteria` with the request context, offer limit, owner and start
  interval;
* `ResourcePoolPolicy<C extends ResourceCriteria>` with `getName()` and
  `accepts(C criteria)`;
* `ResourcePolicyResult`, its enum and bean, and the policy message helpers.

Keep:

* the concrete compute criteria with cores and memory;
* the concrete storage criteria with class, sizes and storage interval;
* the concrete policy kinds and their entity tables.

A policy sees only its criteria. It never sees a query handler and cannot
consume capacity. The compute and storage policy entities remain concrete; only
their result and interface vocabulary is shared.

## Design

### Shared pool package

Add `engine/entities/pool/`:

```text
AbstractResourcePool.java
AbstractResourcePoolEntity.java
```

`AbstractResourcePool` extends `Component` and declares:

```text
int getPriority()
boolean isEnabled()
Iterable<? extends Component> getReservations()
```

`AbstractResourcePoolEntity` is a `@MappedSuperclass` with the priority and
enabled columns and their accessors. Compute and storage pool entities extend
it and remove their duplicate fields. The concrete tables keep the columns, so
the schema does not change.

### Shared allocation package

Add `engine/entities/pool/allocation/`:

```text
AbstractResourceAllocation.java
AbstractResourceAllocationEntity.java
```

`AbstractResourceAllocation` extends `Component` and declares:

```text
Component getPool()
Instant getStart()
Instant getEnd()
```

`AbstractResourceAllocationEntity` is a `@MappedSuperclass` with the start and
end columns and their validation. The concrete entity keeps the typed pool
relation and its dimension columns:

* compute keeps `cores` and `memory`;
* storage keeps `size`.

The concrete `getPool()` methods narrow the return type. JPA cannot map a
generic pool relation without a type discriminator, so the typed relation stays
concrete.

### Shared criteria and policy package

Add `engine/entities/pool/policy/`:

```text
ResourceCriteria.java
ResourcePoolPolicy.java
ResourcePolicyResult.java
ResourcePolicyResultEnum.java
ResourcePolicyResultBean.java
ResourcePoolPolicyMessages.java
```

`ResourceCriteria` provides:

```text
OfferSetRequestParserContext getRequestContext()
int getOfferLimit()
IdentityEntity getOwner()
Interval getStartInterval()
```

`SimpleComputeResourceCriteria` and `SimpleStorageResourceCriteria` extend it.
`SimpleComputeResourceCriteria.getRequest()` stays as a compatibility alias for
`getRequestContext()`.
`ResourcePoolPolicy<C>` has `getName()` and `accepts(C criteria)`.
`ComputePoolPolicy extends ResourcePoolPolicy<SimpleComputeResourceCriteria>`.
`StoragePoolPolicy extends ResourcePoolPolicy<SimpleStorageResourceCriteria>`.

Move the policy result classes from the compute policy package to the shared
package and update the compute and storage policy implementations. No wire
format changes.

### Booking block grid

Add `engine/functional/booking/BookingBlockGrid.java`:

```text
BLOCK_STEP_SECONDS = 60
floorBlock(instant)
ceilBlock(instant)
reservationStart(component)
reservationEnd(component)
allocationCovers(allocation, block)
```

Use it in the Java side of the allocation guards and in tests. The SQL strings
keep using the shared block step and live-phase constants through
`ResourceAllocationQuery`.

The existing compute and storage booking queries keep their own SQL. No query
is rewritten into a generic SQL string, because the tables and dimensions are
different.

### Admin common shapes

Add shared helper types in `spring/webapp`:

```text
PoolResponseFields
AllocationResponseFields
PolicyResponseFields
PoolValidation
AllocationValidation
PolicyValidation
```

`ComputePoolResponse`, `StoragePoolResponse`, the allocation responses and the
policy responses implement the response-field interfaces. The records keep
their existing components and JSON names. The controllers keep their existing
paths and status codes and use the shared validation helpers for the common
fields.

The compute and storage pool request records stay separate because the storage
request carries `storageClass`.

### Concrete refactor

* `AbstractComputeResourcePool` extends `AbstractResourcePool`.
* `AbstractStorageResourcePool` extends `AbstractResourcePool` and keeps
  `getStorageClass()` and `makeOffers`.
* Compute and storage pool entities extend `AbstractResourcePoolEntity`.
* Compute and storage allocation interfaces extend `AbstractResourceAllocation`.
* Compute and storage allocation entities extend
  `AbstractResourceAllocationEntity`.
* Compute and storage policy interfaces extend `ResourcePoolPolicy`.
* The concrete policy implementations keep their current decision logic and
  message text, using the shared result classes.
* Spring factories keep their current constructor wiring and return concrete
  pool and allocation types.

## Changes

1. Add the shared pool interface and mapped entity base.
2. Add the shared allocation interface and mapped entity base.
3. Add the shared criteria, policy interface and policy result classes.
4. Add the block-grid utility and shared allocation-query constants.
5. Add shared admin validation and response-field interfaces.
6. Refactor compute and storage pools, allocations, policies and admin
   controllers onto the shared pieces.
7. Keep `/admin/pools/compute`, `/admin/pools/storage`, the allocation paths,
   policy paths, response fields, configuration keys and pool kind URIs.
8. Add equivalence and seam tests.
9. Run the Java and Python suites.

## Acceptance

* All Java unit tests and the Python `docker`, `mock` and `any` suites pass.
* The admin paths, response fields, configuration keys and pool kind URIs are
  unchanged.
* Compute and storage equivalence tests show the same offers and capacity
  results as before the refactor.
* A test-double bind pool with a different `makeOffers` behaves differently
  without any pipeline change.
* The four questions in #216 are answered in this plan.
* No pool SPI is published.
* The existing state and race tests still pass.

## Tests

### Java

* `ResourcePoolEquivalenceTest` — compute and storage pools expose the same
  priority, enabled and live-reservation view through the shared interface.
* `ResourceAllocationEquivalenceTest` — allocation start/end and block coverage
  are unchanged for compute and storage.
* `ResourcePolicyEquivalenceTest` — the shared policy result and messages are
  unchanged for compute and storage policy decisions.
* `BookingBlockGridTest` — floor, ceiling and hull arithmetic matches the
  values the SQL uses.
* `PoolAdminShapeTest` — compute and storage response records keep their JSON
  fields and implement the shared response interfaces.
* `MakeOffersSeamTest` — a test double bind pool overrides `makeOffers` and the
  storage offer factory sees its offers without a pipeline change.
* Existing pool, allocation, policy, storage and transaction tests still pass.

### Python

* Existing `tests/python/any` admin pool, allocation and policy tests still
  pass with the same fields and status codes.
* Existing storage pool state tests, provisional pipeline tests and release
  tests still pass.
* Existing Docker and mock offer suites produce the same counts, starts and
  sizes as the Stage 9 baseline.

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

Run the new Java test classes:

```bash
./mvnw -o -B \
    -Dmaven.repo.local="${CALYCOPIS_SCRATCH:?}/m2/repository" \
    -Dtest=ResourcePoolEquivalenceTest,ResourceAllocationEquivalenceTest,ResourcePolicyEquivalenceTest,BookingBlockGridTest,PoolAdminShapeTest,MakeOffersSeamTest \
    test
```

Run the Python suites against a docker-profile broker and then a mock-profile
broker:

```bash
pytest -v docker any
pytest -v mock any
```

Run the state tests:

```bash
pytest -v states/test_storage_reservation_pool.py
pytest -v states/test_provisional_storage_pipeline.py
pytest -v states/test_release_and_abandonment.py
```

Report the exact counts and profiles. The baseline before this refactor is
**195 Java tests**, **228 `docker any`**, **222 `mock any`**, **7 Docker storage
state tests**, **1 mock storage pool state test** and **21 storage policy admin
tests**.

Confirm the external surfaces:

```bash
git diff --exit-code main -- \
  openapi \
  java/src/main/resources \
  config.yaml \
  config/pools.yaml \
  java/src/main/java/net/ivoa/calycopis/broker/spring/webapp/RequestsApiDelegateImpl.java \
  java/src/main/java/net/ivoa/calycopis/broker/spring/webapp/DirectApiDelegateImpl.java \
  java/src/main/java/net/ivoa/calycopis/broker/spring/webapp/OffersetsApiDelegateImpl.java \
  java/src/main/java/net/ivoa/calycopis/broker/spring/webapp/SessionsApiDelegateImpl.java
```

Then diff the admin request and response record fields and the controller paths
by inspection or a focused JSON test. They must not change.

## Out of scope

* A published pool SPI or a pool type registry.
* A schema split, storage Prometheus metrics or allocation calendars.
* Pool deletion.
* Bind-specific pool behaviour or a bind-specific `makeOffers` subclass in
  production.
* Changes to the booking pipeline, the confirmation path or the response shape.
* A generic SQL query that mixes compute and storage dimensions.

## Risks

* This is a broad refactor over working code. Land it as one commit with
  equivalence tests, and do not change behaviour or names beyond the shared
  base.
* A `@MappedSuperclass` shares fields without a new table, but Hibernate still
  remaps the concrete pool and allocation roots. Verify the schema and the
  state-test column names after the refactor.
* The allocation pool relation stays concrete. Do not introduce a generic JPA
  relation with a type discriminator; that would be a schema split.
* The policy result package move touches every policy implementation. Keep the
  decision logic and message text unchanged.
* Keep storage class on the storage pool interface, not on the generic pool.
* Keep `makeOffers` concrete. A generic pool that owns the offer query would
  hide the storage class and the type-specific capacity SQL.
* Do not add a pool SPI or registry in this stage.

## Commit

Proposed commit message, subject to explicit approval of the exact change set:

```text
Extract the shared resource pool abstraction

- add shared pool and allocation bases for priority, enabled and windows
- share criteria, policy results and policy interfaces across resource types
- extract the booking block grid and allocation coverage arithmetic
- share common admin validation and response-field shapes
- refactor compute and storage pools, allocations and policies
- keep the admin paths, response fields and makeOffers seam unchanged
- add equivalence and makeOffers seam tests
```

Commit with `bin/agent-commit` only after the exact change set and message are
approved. Push the branch to the fork and open a pull request against
`uksrc/Calycopis-broker` using the upstream token.

## Status

status: completed
details: Implemented on 2026-12-11 on branch
  `20261211-zrq-generic-resource-pool-abstraction`, commit `9f5c8e7d`, and
  merged on `main` as
  [PR #247](https://github.com/uksrc/Calycopis-broker/pull/247) at `6faf338a`.
  Java: 201 tests passed. Docker: 228 passed. Mock: 222 passed. Docker storage
  state tests and release tests: 11 passed, 1 skipped. Storage atomicity and
  allocation race tests: 5 passed. Mock storage pool state test: 1 passed.

## AIMetrics

```text
AIMetrics: [
    {
    "timestamp": "2026-12-11T13:00:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 100,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-11T15:00:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 90,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-11T14:04:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 5,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-11T17:30:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 5,
      "units": "%"
      }
    }]
```
