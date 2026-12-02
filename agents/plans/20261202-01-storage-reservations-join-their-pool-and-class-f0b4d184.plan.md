<!-- f0b4d184-cf40-4b9d-b5df-132900de030e -->
---
todos:
  - id: "plan-records"
    content: "Record the Stage 4 merge and set this stage to in-progress when implementation starts"
    status: completed
  - id: "entity"
    content: "Add the non-null storage reservation pool and storage class columns and accessors"
    status: completed
  - id: "result"
    content: "Carry the storage class and pool through the storage validator result"
    status: completed
  - id: "factory"
    content: "Resolve the default pool for each direct storage reservation in the entity factory"
    status: completed
  - id: "pool-view"
    content: "Add the storage pool's live reservation view"
    status: completed
  - id: "wiring"
    content: "Pass the storage pool factory through both platform implementations"
    status: completed
  - id: "tests"
    content: "Add Java unit coverage and the storage reservation pool state tests"
    status: completed
  - id: "build"
    content: "Compile and run the Java unit tests"
    status: completed
  - id: "suites"
    content: "Run the Python docker and mock suites against a local broker"
    status: completed
  - id: "state-tests"
    content: "Run the storage reservation pool state tests against docker and mock brokers"
    status: completed
  - id: "commit"
    content: "Commit through bin/agent-commit after approval, push the fork and open the pull request"
    status: pending
isProject: false
---
# Plan: Storage reservations join their pool and class

Date: 2026-12-02
Scope: `Calycopis-broker` — the storage reservation pool and storage class
columns, the storage result bean, the direct-path default pool resolution, the
storage pool’s live reservation view, both platform wirings, and the Java and
Python state tests. Offer generation, storage offers, the booking query,
policies and the published schema are untouched.
Issues: [uksrc/Calycopis-broker#78](https://github.com/uksrc/Calycopis-broker/issues/78)
— storage resource pools, stage 5; [#169](https://github.com/uksrc/Calycopis-broker/issues/169)
— booking across resource types; [#216](https://github.com/uksrc/Calycopis-broker/issues/216)
— the eventual generic resource pool abstraction.
Parent: [20261125-01-storage-resource-pools-and-booking-across-resource-types](20261125-01-storage-resource-pools-and-booking-across-resource-types-059e5e37.plan.md).
Builds on: [20261128-02-storage-allocations-and-capacity-over-time](20261128-02-storage-allocations-and-capacity-over-time-478c3ea5.plan.md),
implementation `376ad6d6`, merged as
[PR #237](https://github.com/uksrc/Calycopis-broker/pull/237) at `b37e5137`.
Branch: `20261202-zrq-storage-reservations-pool-and-class`, created from `main`
at `b37e5137`.
Result: in progress on the branch. No commit or pull request yet.

## Target

Every storage reservation records the storage pool and storage class it was
booked under. Both columns are non-null: the pool is a foreign key to the
storage pool table, and the class is the class in force when the reservation
was built.

The direct request path, which still builds storage from validator results
rather than offers, stamps `default-volume` for a `VOLUME` storage result and
`default-bind` for a `BIND` storage result. This applies to every reservation the
path builds, including reservations belonging to an `OFFERED` session.

A storage pool exposes its live storage reservations. The view is scoped to the
pool and uses the same session phases as the booking query, so an `OFFERED`
reservation is present and a rejected or otherwise terminal reservation is not.

Offer and session responses are unchanged. The request path still creates the
same reservations, in the same order, with the same sizes and windows. This
stage records where they came from; it does not yet change where future offers
come from.

## Where we are

Stage 4 is merged on `main` as PR #237 at `b37e5137`; its implementation commit is
`376ad6d6`. Local `main`, `origin/main` and `uksrc/main` all point at
`b37e5137`. The worktree is clean apart from two unrelated untracked notes. The
last verified baseline is 140 Java tests, 207 `docker any` tests, 201 `mock any`
tests and 21 admin storage allocation tests.

The storage pool and allocation tiers already exist:

* `engine/entities/storage/pool/AbstractStorageResourcePool.java`,
  `AbstractStorageResourcePoolEntity.java`, `StorageClass.java` and the
  `simple/` tier.
* `StoragePoolBootstrap` seeds `default-volume` and `default-bind`, each with a
  fallback allocation, and `SimpleStorageResourcePoolEntityFactory` can select a
  pool by UUID, find one by name, list and create.
* `engine/entities/storage/allocation/` and
  `engine/functional/booking/storage/simple/SimpleStorageAllocationQuery.java`
  provide the allocation tier and the pool-scoped guard.

The gaps this stage closes are:

* `AbstractStorageReservation` has no `getPool()` or `getStorageClass()`.
* `AbstractStorageReservationEntity` has no pool foreign key and no class
  column; it only has a session, size columns and lifecycle windows.
* `AbstractStorageResourcePoolEntity` has no reservation collection and no
  `getReservations()` view.
* `AbstractStorageReservationValidator.ResultBean` has no storage class and no
  pool.
* The storage reserve factories receive only the entity repository:
  `SimpleStorageReservationEntityFactoryImpl`,
  `DockerBindMountStorageReservationEntityFactoryImpl`,
  `DockerVolumeMountStorageReservationEntityFactoryImpl` and
  `MockSimpleStorageReservationEntityFactoryImpl`.
* `DockerPlatformImpl` and `MockPlatformImpl` construct those factories with the
  repository only; they do not inject the storage pool factory.
* Auto-created storage from an `http(s)` data resource is built by
  `DockerDataStorageLinkerImpl.linkVolumeMount`, auto-created storage from a
  `file://` data resource by `linkBindMount`, and explicit storage through
  `SimpleStorageReservationValidatorImpl`. None of those results carries a
  class.

The compute precedent is `tests/python/states/test_reservation_pool.py` and the
database helpers in `tests/python/states/conftest.py`. The storage counterpart
will mirror both.

## Design

### Reservation entity

`AbstractStorageReservation` gains:

```java
AbstractStorageResourcePool getPool();
StorageClass getStorageClass();
```

`AbstractStorageReservationEntity` gains two mapped fields:

```java
@JoinColumn(name = "pool", referencedColumnName = "uuid", nullable = false)
@ManyToOne(optional = false, fetch = FetchType.LAZY)
private AbstractStorageResourcePoolEntity pool;

@Enumerated(EnumType.STRING)
@Column(name = "storageclass", nullable = false)
private StorageClass storageClass;
```

The existing constructor keeps its `(session, result)` shape. It reads the pool
and class from the result, then checks both:

* a null pool or class is a programming error, not a request error;
* the pool’s `getStorageClass()` must equal the reservation’s class;
* the class is stored on the reservation, not derived from the pool at read
  time, so a later pool change cannot rewrite history.

No cascade or orphan removal is added. A reservation lifecycle is independent of
the pool, and a pool delete is not part of this stage.

The `storageclass` column lives on `abstractstoragereservations`, not on the
concrete `simplestoragereservations` table. The joined inheritance mapping means
the pool foreign key and the class are both on the abstract table.

### Storage pool view

`AbstractStorageResourcePool` gains:

```java
Iterable<AbstractStorageReservation> getReservations();
```

`AbstractStorageResourcePoolEntity` gains a lazy one-to-many:

```java
@OneToMany(mappedBy = "pool", fetch = FetchType.LAZY)
private List<AbstractStorageReservationEntity> reservations = new ArrayList<>();
```

`getReservations()` copies the reservations whose session is live into a list
and returns that list. It uses `reservation.getSession().isLive()`, the same
predicate the compute pool uses and the same live phases the booking query
counts. It does not expose terminal reservations and does not query a different
set of phases.

### Storage class provenance

`AbstractStorageReservationValidator.Result` gains:

```java
StorageClass getStorageClass();
void setStorageClass(StorageClass storageClass);
AbstractStorageResourcePoolEntity getPool();
void setPool(AbstractStorageResourcePoolEntity pool);
```

`ResultBean` initialises the class to `StorageClass.DEFAULT` (`VOLUME`) and the
pool to null. Accepted results set the class where the class is known:

| Path | Result class |
|---|---|
| Explicit `IvoaSimpleStorageResource` through `SimpleStorageReservationValidatorImpl` | `VOLUME` |
| `http(s)` data linked by `DockerDataStorageLinkerImpl.linkVolumeMount` | `VOLUME` |
| `file://` data linked by `DockerDataStorageLinkerImpl.linkBindMount` | `BIND` |
| Auto-created mock data storage through `MockSimpleStorageReservationValidatorImpl` | `VOLUME` |

The Docker platform deliberately has no explicit-storage validator (issue
#147), so explicit-storage class coverage runs on the mock platform. This stage
does not add Docker explicit-storage support.

Failed and preliminary results do not build reservations, so their default
class is harmless. The accepted result is the only one that reaches the entity
constructor.

### Default pool resolution

`StorageClass` gains a default pool name:

```java
VOLUME -> "default-volume"
BIND   -> "default-bind"
```

`SimpleStorageReservationEntityFactoryImpl` receives the
`SimpleStorageResourcePoolEntityFactory` alongside its repository. Before a
concrete factory constructs a reservation it calls a protected helper:

```java
protected SimpleStorageResourcePoolEntity resolveDefaultPool(
    AbstractStorageReservationValidator.Result result
    );
```

The helper reads the result’s class, finds the matching default pool by name,
checks the pool’s class is the same class, sets both values on the result and
returns the pool. A missing default pool or a class mismatch throws
`IllegalStateException` and fails the request loudly; it must not create a
reservation with a null pool.

The helper is called by:

* `DockerBindMountStorageReservationEntityFactoryImpl.create(session, result, path)`;
* `DockerVolumeMountStorageReservationEntityFactoryImpl.create(session, result)`;
* `MockSimpleStorageReservationEntityFactoryImpl.create(session, result)`.

The bind factory’s `create(session, result)` overload still throws
`UnsupportedOperationException` because a bind mount without a path cannot be
built.

The entity constructor reads the pool and class from the populated result, so
the entity tier stays free of the bootstrap and of Spring. The default pool is
resolved only for the direct path; stage 6 replaces it with the pool carried by
a storage offer.

### Platform wiring

`DockerPlatformImpl` and `MockPlatformImpl` inject the existing
`SimpleStorageResourcePoolEntityFactory` bean and pass it into the storage
reservation factories they construct. The bind, volume and mock factories gain
the factory constructor parameter in turn. No new Spring component is needed:
`SpringSimpleStorageResourcePoolEntityFactoryImpl` is already a `@Component`.

The bootstrap runs as an `ApplicationRunner` and seeds the default pools before
requests are served. A missing default pool therefore indicates a broken
configuration or startup ordering, which the factory treats as a programming
error.

### Request path

`OfferSetRequestParserImpl` still validates storage, then builds compute, then
builds storage and data. The only change in that sequence is that the storage
factory now resolves and stamps the default pool and class. The parser, offer
set entity, session factory, storage lifecycle rules and response beans are
unchanged.

`AbstractStorageReservationEntity.makeBean` and the concrete `fillBean` methods
do not expose the pool or class, so offer and session JSON stays exactly as it
is.

## Tests

### Java unit tests

* Extend `StorageClassTest` with the two default pool name mappings and a check
  that `DEFAULT` is `VOLUME`.
* Add a small result-bean unit test asserting that an accepted result defaults
  to `VOLUME` and accepts an explicit `BIND` class and a pool.
* Keep the existing storage allocation, pool bootstrap and query tests passing.
  The factory constructor changes touch their setup only where a storage
  reservation factory is constructed directly.

### Python state tests

Extend `tests/python/states/conftest.py` with read-only helpers:

* `storage_pool_uuid(name)` for `default-volume` and `default-bind`;
* `storage_reservation_pool(session_uuid)`;
* `storage_reservation_class(session_uuid)`;
* `live_storage_reservation_sessions(pool_uuid)`;
* `storage_reservation_pool_column_is_not_null()`;
* `storage_reservation_pool_foreign_key_count()`;
* `storage_reservation_class_column_is_not_null()`.

Add `tests/python/states/test_storage_reservation_pool.py` for the docker
profile:

* an `http(s)` data resource creates storage on `default-volume` with class
  `VOLUME`;
* a `file://` data resource creates storage on `default-bind` with class `BIND`;
* the pool and class columns are `NOT NULL`, and the pool column has a foreign
  key;
* the storing pool’s live view contains the `OFFERED` session and excludes it
  after the session is `REJECTED`;
* another pool’s live view does not contain the session.

Add `tests/python/states/test_storage_reservation_pool_mock.py` for the mock
profile:

* an explicit `IvoaSimpleStorageResource` creates storage on `default-volume`
  with class `VOLUME`;
* the stored size and data cross-reference still match the existing mock
  storage registration tests.

The existing `tests/python/mock/test_storage_registration.py` and the session,
booking and allocation suites remain unchanged.

## Acceptance

* Every storage reservation, including one belonging to an `OFFERED` session,
  has a non-null pool foreign key and a non-null stored storage class.
* Explicit storage, `http(s)` storage and `file://` storage get `VOLUME`,
  `VOLUME` and `BIND` respectively.
* The direct path stamps `default-volume` for `VOLUME` and `default-bind` for
  `BIND`; a missing or mismatched default pool fails loudly instead of storing a
  null.
* A pool’s `getReservations()` returns only that pool’s live storage
  reservations; terminal sessions are excluded.
* Offer and session responses are unchanged, and the Python `docker any` and
  `mock any` suites pass.
* The new docker and mock state tests pass, and the stored pool and class are
  asserted directly in the database.
* No OpenAPI source, security matcher, offer generation, storage booking query,
  storage lifecycle rule or published schema changes.
* Java compile and unit tests pass.
* The parent plan records the Stage 4 merge at `b37e5137` and the start of this
  stage.

## Out of scope

* Storage offers, `makeOffers`, `SimpleStorageOffer` or
  `SimpleStorageResourceCriteria`; stage 6.
* Scoping the allocation guard’s demand side to one pool; stage 6.
* Storage pool policies, priority ordering of storage offers, or choosing
  between multiple pools in the request path.
* Any public API change to offer, session or storage reservation responses.
* A storage reservation admin endpoint, or a migration/backfill for existing
  reservation rows.
* Docker explicit-storage support (issue #147).
* A generic resource pool or generic reservation abstraction.

## Risks

* **A missed class is an accepted result with no class.** Every accepted result
  path must set its class; the entity constructor must fail fast if it is null.
  Do not fall back to `VOLUME` in the factory for a bind result, because that
  would silently turn a bind reservation into a volume reservation.
* **Default pool lookup is a boot dependency.** The factory can only resolve a
  default after `StoragePoolBootstrap` has seeded it. Treat a missing pool as a
  programming error, and test the bootstrap before the request path.
* **The pool class is copied, not derived.** The reservation stores the class in
  force when it was built. Do not replace the stored class with
  `pool.getStorageClass()` in the bean or query, because that would rewrite
  historical reservations if a pool is changed later.
* **The joined table.** The pool foreign key and `storageclass` live on
  `abstractstoragereservations`. A query that reads only
  `simplestoragereservations` will not see either column. Read through the
  abstract entity or join the abstract table.
* **The live view is not the capacity query.** `getReservations()` is a Java
  view with a session-phase predicate. The capacity guard remains the SQL query
  from stage 4 and must not be rewritten to call the view; stage 6 owns the
  scoped booking query.
* **Lazy session access in the view.** The view reads each reservation’s
  session to decide whether it is live. This is acceptable for the admin and
  state tests; do not turn it into a per-row query unless stage 6 needs it.
* **The schema is recreated.** `ddl-auto: create` recreates the tables and the
  default pools on every broker start. There is no migration or backfill in this
  stage, and no existing reservation rows survive a restart.
* **Mock only for explicit storage.** The Docker platform intentionally has no
  explicit-storage validator. Do not add one to make the state test uniform, and
  do not claim Docker explicit-storage coverage this stage does not have.
* **No response change.** The new columns are internal. Do not add them to
  `IvoaAbstractStorageResource`, the offer beans or the session response to make
  the tests easier; the state tests read the database.

## Verification

Run the Java build and unit tests from the repository root, with Maven in
`java/`:

```bash
source bin/versions.sh config.yaml
(
    cd java
    MAVEN_USER_HOME="${CALYCOPIS_SCRATCH:?}/m2" \
        mvn -Dmaven.repo.local="${CALYCOPIS_SCRATCH:?}/m2/repository" test
)
```

Build the broker image from the packaged jar only if the Python suites need a
new image. Run the Python suites against a docker-profile broker and then a
mock-profile broker, following `tests/python/bin/run-tests.sh`. Report the
counts for:

* `docker any`;
* `mock any`;
* the new `states/test_storage_reservation_pool.py` on the docker broker;
* the new `states/test_storage_reservation_pool_mock.py` on the mock broker.

The state suites are manual because they need direct database access; do not add
them to `run-tests.sh`.

Also confirm that the change set does not touch these paths:

```bash
git diff --stat main
git diff --exit-code main -- \
  openapi \
  java/src/main/resources \
  java/src/main/java/net/ivoa/calycopis/broker/engine/functional/booking \
  java/src/main/java/net/ivoa/calycopis/broker/spring/webapp
```

The booking query, OpenAPI sources, resources and webapp responses must show no
changes. Do not report a suite as passing without the exact command and broker
profile.

## Commit

Proposed commit message, subject to explicit approval of the exact change set:

```text
Attach storage reservations to their pool and class

- add the non-null pool and storage class to storage reservations
- carry the class through the storage validator results
- resolve the default pool for each direct storage reservation
- add the storage pool's live reservation view
- wire the storage pool factory into both platforms
- add Java unit coverage and storage reservation pool state tests
```

The AIMetrics interval covers the implementation. Commit with `bin/agent-commit`
only after the exact change set and message are approved.
Push the branch to the fork and open a pull request against
`uksrc/Calycopis-broker` using the upstream token.

## Status

status: in-progress
details: Implementation is complete and verified on 2026-12-02 on branch
  `20261202-zrq-storage-reservations-pool-and-class` from `main` at `b37e5137`.
  Storage reservations now store a non-null default pool and class, the result
  bean carries both, the direct path resolves the default pool, and the pool
  exposes its live reservations. Java tests: 143 passed. Docker suite: 207
  passed, including the three new storage pool state tests. Mock suite: 201
  passed, including the new explicit storage pool state test. No commit or pull
  request yet.

## AIMetrics

```text
AIMetrics: [
    {
    "interval": "2026-12-02T05:03:36/2026-12-02T05:55:00",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.0-rc.2",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 100,
      "units": "%"
      }
    }
  ]
```
