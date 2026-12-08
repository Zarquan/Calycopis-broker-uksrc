<!-- f7c0767b-53a7-40d4-9230-a17776199840 -->
---
todos:
  - id: "plan-records"
    content: "Record the Stage 6 merge and set this stage to in-progress in the parent plan when implementation starts"
    status: completed
  - id: "ordering"
    content: "Add enabled storage-pool ordering by class, priority, name and UUID"
    status: completed
  - id: "pool-update"
    content: "Add the storage pool priority and enabled update endpoint"
    status: completed
  - id: "policy-entity"
    content: "Add the storage policy entity, kinds, validation, factory and repository"
    status: completed
  - id: "policy-routing"
    content: "Apply storage policies before the booking query and record decline messages"
    status: completed
  - id: "admin-policies"
    content: "Add the storage policy collection and individual admin endpoints"
    status: completed
  - id: "bootstrap"
    content: "Seed storage policies from pools.yaml and disable pools with invalid policies"
    status: completed
  - id: "config"
    content: "Add storage pool and policy examples to config/pools.yaml"
    status: completed
  - id: "tests"
    content: "Add Java policy, ordering, bootstrap and offer tests plus Python admin tests"
    status: completed
  - id: "build"
    content: "Compile and run the Java unit tests"
    status: completed
  - id: "suites"
    content: "Run the Python docker and mock suites and the storage state tests"
    status: completed
  - id: "commit"
    content: "Commit through bin/agent-commit after approval, push the fork and open the pull request"
    status: pending
isProject: false
---
# Plan: Several storage pools, each with its own policy

Date: 2026-12-07
Scope: `Calycopis-broker` — storage pool priority and enabled ordering, the
storage pool policy entity and its four kinds, policy application in the
storage offer seam, the storage pool and policy admin endpoints, the startup
config seed, `config/pools.yaml` examples, and the Java and Python tests. Offer
generation, the request path, the booking query, the published schema and the
compute implementation are untouched.
Issues: [uksrc/Calycopis-broker#78](https://github.com/uksrc/Calycopis-broker/issues/78)
— storage resource pools, stage 7; [#169](https://github.com/uksrc/Calycopis-broker/issues/169)
— booking across resource types; [#216](https://github.com/uksrc/Calycopis-broker/issues/216)
— the eventual generic resource pool abstraction.
Parent: [20261125-01-storage-resource-pools-and-booking-across-resource-types](20261125-01-storage-resource-pools-and-booking-across-resource-types-059e5e37.plan.md).
Builds on: [20261207-01-the-storage-pool-makes-storage-offers](20261207-01-the-storage-pool-makes-storage-offers-2556f339.plan.md),
implementation `8321539a`, merged as
[PR #240](https://github.com/uksrc/Calycopis-broker/pull/240) at `53742dc5`.
Branch: `20261207-zrq-several-storage-pools-each-with-its-own-policy`, created
from `main` at `53742dc5`.
Result: implemented and verified on the branch; no commit or pull request yet.

## Target

Storage pools of one storage class form an ordered list. The list contains only
enabled pools, ordered by priority, name and UUID, so the pipeline can ask them
in a deterministic order. A volume list never contains a bind pool, and a bind
list never contains a volume pool.

Each pool decides through its own policies whether a storage request is its
business. A pool with no policies accepts every request for its class. A pool
with policies accepts only when all of them accept. The first declining policy
makes the pool return no offers, records one message naming the pool and the
policy, and appends that policy's reasons.

Policies are applied in the storage pool's `makeOffers` seam before the booking
query. A pool that declines, or whose class does not match, does not run the
query. The request path still builds storage reservations from validator
results, so offer and session responses are unchanged.

## Where we are

Stage 6 is merged on `main` as PR #240 at `53742dc5`; its implementation commit
is `8321539a`. The storage pool now has `makeOffers`, the storage offer classes
and query, the allocation guard is demand-scoped to its pool, and both platforms
expose the offer factory and query handler.

The existing storage pool tier already has:

* `priority` and `enabled` columns on `AbstractStorageResourcePoolEntity`, with
  getters and setters, seeded by `StoragePoolBootstrap`.
* `StorageClass` and the two seeded pools `default-volume` and `default-bind`.
* `SimpleStorageResourcePoolEntityFactory` with `select`, `findByName`, `list`
  and two `create` methods. It has no enabled/class ordering and no `update`.
* `SimpleStorageResourcePoolEntityRepository` with `findByName` and `findAll`.
* `AdminStoragePoolsController` with create, list and select. It has no update
  endpoint and no policy endpoints.

The gaps this stage closes are:

* No enabled storage-pool ordering by class, priority, name and UUID.
* No storage pool update endpoint for priority and enabled.
* No storage policy entity, kind, validation, factory, repository or runtime
  policy classes.
* `makeOffers` has no policy loop and no decline messages.
* No storage policy admin endpoints, request records or problem types.
* `StoragePoolSpec` has no policies list; `StoragePoolBootstrap` seeds no
  policies and cannot disable a pool for an invalid configured policy.
* `config/pools.yaml` shows no storage policy examples.

The compute precedent is:

* `ComputePoolSpec`, `ComputePolicySpec`, `ComputePoolBootstrap` and
  `SimpleComputePoolPolicyValidation`.
* `SimpleComputePoolPolicyEntity`, its factory and repository.
* `PoolPolicy`, `PoolPolicyResult`, `PoolPolicyResultBean`,
  `PoolPolicyResultEnum` and the four compute policy implementations.
* `AdminComputePoolsController` update, `AdminComputePoolPoliciesController`,
  `AdminComputePoliciesController`, `ComputePolicyRequest`,
  `ComputePolicyRequestValidation` and `ComputePolicyResponse`.
* `SimpleComputePoolPolicyTest`, `SimpleComputeResourcePoolOffersTest`,
  `StoragePoolBootstrapTest` and the Python admin compute policy tests.

The last verified baseline is **169 Java tests**, **207 `docker any`**, **201
`mock any`**, **3 docker storage pool state tests** and **1 mock storage pool
state test**.

## Design

### Pool ordering and update

`SimpleStorageResourcePoolEntityFactory` gains:

```java
List<SimpleStorageResourcePoolEntity> listEnabled(StorageClass storageClass);
SimpleStorageResourcePoolEntity update(
    SimpleStorageResourcePoolEntity entity,
    int priority,
    boolean enabled
    );
```

`listEnabled` calls
`findByEnabledTrueAndStorageClassOrderByPriorityAscNameAscUuidAsc`. The ordering
matches compute. It deliberately takes the class rather than a "both classes"
flag, so a caller cannot accidentally ask a volume pool for bind work.

The repository gains the corresponding derived query. The factory update
persists the same entity after setting priority and enabled, mirroring the
compute factory.

`AdminStoragePoolsController` gains `POST /{uuid}` with a hand-written
`StoragePoolUpdateRequest(Integer priority, Boolean enabled)`. A request that
sets neither field is `400`; a negative priority is `400`; an unknown or
malformed pool identifier is `404` or `400`. The response is the existing
`StoragePoolResponse`, which already carries priority and enabled.

### Storage policy entity

Add `engine/entities/storage/pool/policy/`:

* `SimpleStoragePoolPolicyEntity` — JPA row in
  `simplestoragepoolpolicies`, with the pool foreign key, kind, name, size
  bounds, username, hours and created timestamp.
* `SimpleStoragePoolPolicyKind` — `SIZE_FLOOR`, `SIZE_CEILING`, `OWNER`,
  `TIME_WINDOW`, with the same upper-case and lower-case hyphenated parsing as
  the compute kind.
* `SimpleStoragePoolPolicyValidation` — shared by the admin endpoints and the
  startup seed.
* `SimpleStoragePoolPolicyEntityFactory` and its Spring implementation.
* `SimpleStoragePoolPolicyEntityRepository` and its Spring repository.

`SimpleStorageResourcePoolEntity` gains a lazy `@OneToMany(mappedBy = "pool")`
collection ordered by `created ASC, uuid ASC`, with `getPolicies()` and
`addPolicy()`.

The row stores the configuration and builds a runtime policy only when a
request needs a decision. A pool with no policies pays nothing for them.
`makePolicy()` is overridable, so a test double can route on owner or time
without changing the pool body or the offer factory.

### Policy kinds

The four kinds use the storage criteria from Stage 6:

* `size-floor` — accepts when `criteria.getMinSize()` is at least the configured
  minimum, in GiB. The floor is inclusive.
* `size-ceiling` — accepts when `criteria.getMaxSize()` is at most the configured
  maximum, in GiB. The ceiling is inclusive.
* `owner` — accepts when the request owner's username equals the configured
  username. It reads `criteria.getOwner()`.
* `time-window` — accepts when the requested start interval begins inside a UTC
  hour window. The start hour is inclusive, the end exclusive, and overnight
  windows are not supported. It reads `criteria.getStartInterval()`; a missing
  requested start uses the current time, matching compute.

The size rules are deliberately conservative for a min/max request: a floor
pool requires the smallest requested size to reach the floor, and a ceiling pool
requires the largest requested size to fit under the ceiling. A request whose
range straddles a bound is declined by that pool.

Runtime interfaces and classes:

* `StoragePoolPolicy` — `getName()` and
  `PoolPolicyResult accepts(SimpleStorageResourceCriteria criteria)`.
* `SizeFloorPolicy`, `SizeCeilingPolicy`, `OwnerPolicy`, `TimeWindowPolicy`.
* `StoragePoolPolicyMessages` — a small storage-local helper that builds the
  same INFO decline shape as the compute `PoolPolicyMessages`, because that
  helper is package-private.

The result types reuse the existing compute `PoolPolicyResult`,
`PoolPolicyResultBean` and `PoolPolicyResultEnum` unchanged. The generic policy
result and message extraction remains Stage 10 work.

Each policy kind has its own reason type, for example
`urn:storage-policy-size-floor` and `urn:storage-policy-owner`.

### Policy application

`AbstractStorageResourcePoolEntity.makeOffers` keeps its current order:

1. reject null criteria or query handler;
2. return empty when the criteria class does not match the pool class;
3. return empty when the offer limit is not positive;
4. apply every policy in creation order;
5. build and run the storage query only when every policy accepts;
6. stamp and cap the returned offers.

When a policy declines, the pool adds one request-context message:

```text
urn:storage-pool-declined
Storage pool [${pool}] declined the request because policy [${policy}] rejected it.
```

It then appends the policy's reason messages and returns no offers. The query
handler is not called. A pool with no policies reaches the query exactly as it
did in Stage 6.

### Admin endpoints

Add `AdminStoragePoolPoliciesController` at `/admin/pools/storage`:

* `GET /{uuid}/policies` — list one pool's policies in creation order;
* `POST /{uuid}/policies` — create one policy.

Add `AdminStoragePoliciesController` at `/admin/policies/storage`:

* `GET /{uuid}` — select one policy;
* `POST /{uuid}` — update one policy;
* `DELETE /{uuid}` — delete one policy.

Add hand-written records:

* `StoragePolicyRequest(kind, name, minimumSize, maximumSize, username,
  startHour, endHour)`.
* `StoragePolicyResponse(uuid, pool, kind, name, minimumSize, maximumSize,
  username, startHour, endHour, created)`.
* `StoragePolicyRequestValidation` and `ValidatedPolicy`.

Add problem types:

* `INVALID_STORAGE_POLICY`;
* `STORAGE_POLICY_NOT_FOUND`;
* `STORAGE_POLICY_NAME_IN_USE`.

The existing `/admin/**` security matcher already protects these paths; no
security matcher change is needed.

### Bootstrap and configuration

`StoragePoolSpec` gains `List<StoragePolicySpec> policies`. Add
`StoragePolicySpec` with kind, name, minimumSize, maximumSize, username,
startHour and endHour.

`StoragePoolBootstrap` gains the `SimpleStoragePoolPolicyEntityFactory`
dependency. It validates configured policies before creating a pool. An invalid
policy disables the pool rather than being skipped. The two default pools are
still always seeded. A pool with no policies is permissive, as before.

The bootstrap seeds policies after allocations. On an existing pool with an
invalid configured policy, it disables the pool through the new factory update.

`config/pools.yaml` gains storage examples:

* a generic volume pool;
* a bind pool;
* a small/large volume pair with size ceiling and size floor policies;
* an owner/time-window pool.

The examples are disabled by default, so copying the file does not change the
active pools in the existing suites. The two defaults remain enabled.

## Changes

1. Add `listEnabled(StorageClass)` and `update` to the storage pool factory and
   repository; add the derived enabled/class ordering query.
2. Add `StoragePoolUpdateRequest` and the storage pool update endpoint.
3. Add `SimpleStoragePoolPolicyEntity`, kind, validation, factory, repository,
   runtime policy interface and four implementations.
4. Add the policy collection to `SimpleStorageResourcePoolEntity`.
5. Apply policies and decline messages in `makeOffers`.
6. Add the storage policy admin request, response, validation and two
   controllers; add the three storage policy problem types.
7. Add `StoragePolicySpec` and the `policies` list to `StoragePoolSpec`; seed
   policies and disable invalid pools in `StoragePoolBootstrap`.
8. Add storage pool and policy examples to `config/pools.yaml`.
9. Add the Java and Python tests listed under **Tests**.
10. When implementation starts, record the Stage 6 merge and this stage in the
    parent plan.

## Acceptance

* Enabled volume pools and enabled bind pools form separate ordered lists; a
  volume list never contains a bind pool.
* Ordering is priority, then name, then UUID, and disabled pools are absent.
* A large volume request is accepted by a large volume pool and declined by a
  small volume pool; a small request does the reverse.
* A bind request is considered only by bind pools, even when a volume pool has a
  policy that would otherwise accept it.
* A request between a floor and a ceiling pool is declined by both, and both
  reasons appear in the request messages.
* A pool with no policies accepts every request for its class.
* A pool with several policies accepts only when all accept, and the first
  decline stops the pool before its booking query.
* An invalid configured policy disables its pool rather than making it
  permissive.
* The storage pool update endpoint changes priority and enabled, refuses a
  negative priority, and refuses an empty update.
* The policy admin endpoints support create, list, select, update and delete,
  duplicate-name `409`, invalid-policy `400`, unknown-policy `404` and the
  existing admin authority rules.
* The request path, offer generation, OpenAPI schema and webapp offer/session
  responses are unchanged.
* Java compile and unit tests pass; both Python suites and the storage state
  tests pass.

## Tests

### Java

* `SimpleStoragePoolPolicyTest` — floor, ceiling, owner and time-window decisions,
  inclusive bounds, the absence of an owner or start interval, and the reason
  messages.
* `SimpleStoragePoolPolicyValidationTest` — kind parsing, required fields,
  forbidden fields, positive size bounds and the time-window hour rules.
* `SimpleStorageResourcePoolOffersTest` — policy decline returns no offers and
  does not call the query handler; a pool with no policies still queries; class
  mismatch still short-circuits; the decline message names the pool and policy;
  the reason messages are appended.
* `SimpleStorageResourcePoolEntityFactoryTest` — enabled/class filtering and
  priority/name/UUID sorting, plus `update` persistence.
* `StoragePoolBootstrapTest` — policies are seeded, invalid policies disable the
  pool, and both defaults are still seeded.
* `PoolsSettingsImplTest` — storage policy entries bind from `pools.yaml`.

### Python

* New `tests/python/any/test_admin_storage_pool_policies.py`:
  * pool update priority/enabled;
  * negative priority and empty update rejected;
  * policy CRUD;
  * upper-case kind accepted;
  * duplicate name `409`;
  * invalid policy bodies `400`;
  * unknown pool/policy `404`;
  * malformed identifiers `400`;
  * unauthenticated `401` and non-admin `403`.
* Existing `tests/python/any/test_admin_storage_pools.py` still passes.
* No Python state test is added; direct policy routing is covered by the Java
  pool tests. The existing storage reservation pool state tests still run.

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
    -Dtest=SimpleStoragePoolPolicyTest,SimpleStoragePoolPolicyValidationTest,SimpleStorageResourcePoolOffersTest,SimpleStorageResourcePoolEntityFactoryTest,StoragePoolBootstrapTest,PoolsSettingsImplTest \
    test
```

Run the Python suites against a docker-profile broker and then a mock-profile
broker, as in Stage 6:

```bash
pytest -v docker any
pytest -v mock any
pytest -v any/test_admin_storage_pool_policies.py
```

Run the existing storage state tests against the matching broker:

```bash
pytest -v states/test_storage_reservation_pool.py
pytest -v states/test_storage_reservation_pool_mock.py
```

Report the counts. The baseline before this stage was **169 Java tests**, **207
`docker any`**, **201 `mock any`**, **3 docker storage pool state tests** and
**1 mock storage pool state test**. The verified result is **185 Java tests**,
**228 `docker any`**, **222 `mock any`**, **3 docker storage pool state tests**
and **1 mock storage pool state test**. The storage policy admin tests add
**21 tests** to both Python suites; the state-test counts stay at 3 and 1.

Confirm the request-path and schema surfaces are untouched:

```bash
git diff --stat main
git diff --exit-code main -- \
  openapi \
  java/src/main/resources \
  java/src/main/java/net/ivoa/calycopis/broker/engine/functional/booking \
  java/src/main/java/net/ivoa/calycopis/broker/spring/webapp/RequestsApiDelegateImpl.java \
  java/src/main/java/net/ivoa/calycopis/broker/spring/webapp/DirectApiDelegateImpl.java \
  java/src/main/java/net/ivoa/calycopis/broker/spring/webapp/OffersetsApiDelegateImpl.java \
  java/src/main/java/net/ivoa/calycopis/broker/spring/webapp/SessionsApiDelegateImpl.java
```

## Out of scope

* Asking several storage pools from the request path; stage 8.
* The provisional compute-and-storage pipeline, candidate matching and
  confirmation; stage 8.
* Storage metrics, the generic resource pool abstraction and a published SPI;
  stage 10.
* A storage offer in an offer-set or session response.
* Changes to the storage booking query, the allocation guard or the storage
  reservation lifecycle.
* A migration or backfill; Hibernate recreates the schema on broker restart.
* Compute pool changes beyond reusing its policy result shape.

## Risks

* Configuration diagnostics matter. An invalid policy must disable its pool, and
  the log must name the pool and policy so an operator can see the mistake.
* Keep one decline message per pool, naming the policy, and append only that
  policy's reasons. Do not emit one message per policy.
* Class filtering and policy filtering must happen before the query. A declined
  pool must not consume capacity or run a booking query.
* The ordering query must be deterministic when priorities tie and must filter
  by both enabled and class.
* The admin records are off-schema and hand-written; keep the compute endpoint
  shapes and authority rules consistent without copying compute-specific names
  into the storage paths.
* The config examples must be disabled by default so the existing suites do not
  acquire extra active pools.
* The policy result types are borrowed from the compute package until Stage 10.
  Do not change the compute classes in this stage.

## Commit

Proposed commit message, subject to explicit approval of the exact change set:

```text
Several storage pools, each with its own policy

- order enabled storage pools by class, priority, name and UUID
- add the storage pool policy kinds, validation and persistence
- apply storage policies before the booking query
- add storage pool and policy admin endpoints
- seed storage policies and disable pools with invalid policies
- add storage pool and policy examples to the configuration
- add Java and Python coverage for ordering, policies and admin endpoints
```

Commit with `bin/agent-commit` only after the exact change set and message are
approved. Push the branch to the fork and open a pull request against
`uksrc/Calycopis-broker` using the upstream token.

## Status

status: in-progress
details: Implementation is complete and verified on 2026-12-07 on branch
  `20261207-zrq-several-storage-pools-each-with-its-own-policy` from `main` at
  `53742dc5`. Stage 6 was implemented as `8321539a` and merged as
  [PR #240](https://github.com/uksrc/Calycopis-broker/pull/240) at `53742dc5`.
  Java: 185 tests passed. Docker: 228 passed. Mock: 222 passed. Docker storage
  pool state tests: 3 passed. Mock storage pool state test: 1 passed. Storage
  policy admin tests: 21 passed. No commit or pull request yet.

## AIMetrics

```text
AIMetrics: [
    {
    "timestamp": "2026-12-07T19:25:21",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 100,
      "units": "%"
      }
    },
    {
    "interval": "2026-12-07T19:30:00/2026-12-07T20:00:00",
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
