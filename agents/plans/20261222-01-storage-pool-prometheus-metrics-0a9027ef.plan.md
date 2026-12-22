<!-- 0a9027ef-d176-462d-9530-08539caff938 -->
---
todos:
  - id: "branch"
    content: "Create a branch from main at bca70c9a"
    status: completed
  - id: "engine-metrics"
    content: "Add the storage pool metrics query, row and query handler"
    status: completed
  - id: "spring-metrics"
    content: "Add the Spring query handler and scheduled storage metrics publisher"
    status: completed
  - id: "java-tests"
    content: "Add Java unit tests for the storage query builder and publisher"
    status: completed
  - id: "python-test"
    content: "Extend the Python actuator metrics test to cover storage"
    status: completed
  - id: "dashboard"
    content: "Add four raw storage panels and two percentage panels to the dashboard"
    status: completed
  - id: "docs"
    content: "Update application.yaml, the Prometheus comment and the documentation"
    status: completed
  - id: "verify"
    content: "Run the Java tests, Python tests and static checks"
    status: completed
  - id: "commit"
    content: "Present the diff and commit message for approval; do not commit until approved"
    status: completed
isProject: true
---
# Plan: Storage pool Prometheus metrics and Grafana capacity panels

Date: 2026-12-22
Scope: `Calycopis-broker` — storage pool Prometheus gauges, the provisioned Grafana dashboard, Java and Python tests, and documentation. No OpenAPI schema, generated client, public REST API, database migration or configuration-key changes.
Issue:
 * [uksrc/Calycopis-broker#249](https://github.com/uksrc/Calycopis-broker/issues/249) — Add storage metrics.
Builds on:
 * [20261120-03-grafana-compute-pool-metrics](../20261120-03-grafana-compute-pool-metrics-310c62f0.plan.md) — compute pool gauges and the dashboard.
 * [20261125-01-storage-resource-pools-and-booking-across-resource-types](../20261125-01-storage-resource-pools-and-booking-across-resource-types-059e5e37.plan.md) — storage pools, allocations and reservations.

## Goal

Add operational Prometheus metrics for storage pools and six new Grafana panels:

 * four raw storage panels, matching the compute cores/memory panels:
   * allocated storage for a pool, in GiB;
   * reserved storage for a pool, in GiB;
   * available storage for a pool, in GiB;
   * allocated vs reserved storage for a pool, in GiB;
 * two percentage overlay panels:
   * percentage available/used for all compute pools in one graph;
   * percentage available/used for all storage pools in one graph.

The dashboard has fourteen panels after the change: the existing eight compute
panels, four storage panels, and two percentage panels.

Success means `/actuator/prometheus` exposes storage pool capacity in bytes, the
storage panels display GiB, the percentage panels overlay every pool, and the
Java and Python suites and static checks pass.

## Decisions

 1. Add one storage gauge, not percentage gauges. Grafana derives the
    percentages from the raw gauges.
 2. Expose `calycopis_storage_pool_bytes` with tags `pool`, `pool_uuid`,
    `state` and `storage_class`. Storage sizes are stored in GiB; the publisher
    converts to bytes with `1_073_741_824`, matching compute memory.
 3. Keep separate storage query, row, handler and publisher classes. Do not
    refactor the working compute publisher.
 4. Reuse `calycopis.broker.metrics.pool-refresh-milliseconds` for both
    publishers. No new configuration key.
 5. Compute percentages use allocated cores as the denominator. Memory remains
    covered by the existing memory panels.
 6. Each percentage panel shows two series per pool: used
    (`reserved / allocated`) and available (`available / allocated`).
 7. Keep the dashboard uid `calycopis-compute-pools` and the existing filename,
    but retitle it `Calycopis resource pools`. This avoids leaving a stale
    second dashboard in an existing monitoring config volume.
 8. Do not change the compute metrics classes.

## Metric contract

| Metric | Type | Labels | Unit |
|---|---|---|---|
| `calycopis_storage_pool_bytes` | gauge | `pool`, `pool_uuid`, `state`, `storage_class` | bytes |

`state` is `allocated`, `reserved` or `available`. Values are evaluated for the
60-second block containing the refresh instant:

 * allocated — the sum of the pool's allocation sizes whose windows cover the
   block, converted from GiB to bytes;
 * reserved — the sum of `COALESCE(maxofferedsize, maxrequestedsize)` over live
   storage reservations whose preparing/available/releasing hull covers the
   block, converted from GiB to bytes;
 * available — allocated minus reserved, unclamped, so a negative value exposes
   over-commit.

The live phases are `OFFERED`, `ACCEPTED`, `WAITING`, `PREPARING`, `AVAILABLE`,
`RUNNING` and `RELEASING`. Open-ended allocations cover every block from their
start. Allocation and reservation ends round outward to whole blocks.

## Changes

### Engine metrics

New files under `engine/functional/metrics/`:

 * `StoragePoolMetricsQuery` — the raw SQL and `build(Instant)`.
 * `StoragePoolMetricsRow` — one pool's storage class and allocated/reserved
   sizes in GiB.
 * `StoragePoolMetricsQueryHandler` — the query handler interface.

The query reads `Components`, `AbstractStorageResourcePools`,
`AbstractStorageAllocations`, `AbstractStorageReservations`,
`SimpleStorageReservations`, `LifecycleComponents` and
`SimpleExecutionSessions`, and uses `SimpleStorageAllocationQuery` for the block
step.

### Spring metrics

New files under `spring/metrics/`:

 * `SpringStoragePoolMetricsQueryHandlerImpl` — the `JdbcTemplate` row mapper.
 * `StoragePoolMetricsPublisher` — a `MeterBinder` with a scheduled refresh,
   gauge reconciliation, GiB-to-byte conversion and failure handling.

A refresh before `bindTo()` is a no-op. A query failure logs a warning and keeps
the previous snapshot. Gauges for pools that disappear are removed.

### Grafana dashboard

Modify `docker/monitoring/grafana/dashboards/calycopis-compute-pools.json`:

 * update the title, description, tags and version;
 * keep every existing compute panel unchanged;
 * add the `storage_pool` query variable;
 * add panels 9–12 for allocated, reserved, available and allocated-vs-reserved
   storage, in GiB;
 * add panel 13 for compute percentage used/available;
 * add panel 14 for storage percentage used/available.

The storage panels divide `calycopis_storage_pool_bytes` by `1073741824` and
use the `gbytes` unit. The percentage panels use the `percent` unit and filter
the denominator with `> 0` so a pool with no allocation has no percentage
series.

### Configuration and comments

 * `application.yaml` — update the refresh comment to mention compute and
   storage metrics.
 * `docker/monitoring/prometheus/prometheus.yml` — update the refresh comment.
 * No deployment script or container changes.

### Tests

New Java tests:

 * `StoragePoolMetricsQueryTest` — query constant, block substitution, source
   tables, live phases, offered-then-requested sizes and storage class.
 * `StoragePoolMetricsPublisherTest` — gauge registration and values, byte
   conversion, negative available, stale gauge removal, refresh before bind,
   failure keeps the previous snapshot, refresh updates rather than duplicates,
   and the storage class tag.

Extend `tests/python/any/test_actuator_metrics.py` with a storage pool, a known
allocation, a poll of `/actuator/prometheus`, and assertions for the allocated,
reserved and available storage bytes and the `storage_class` label. The existing
`storage-` test-pool prefix already disarms the test pool.

### Documentation

 * `docs/deployment.md` — metric contract, storage semantics, the fourteen
   dashboard panels, the two template variables and verification commands.
 * `AGENTS.md` — metrics paragraph, package layout, monitoring directory and
   Python test row.
 * `demo/README.md` — dashboard name.

## Verification

 * Java: `./mvnw -o -B test` from `java`.
 * Python: `pytest -v tests/python/any/test_actuator_metrics.py` against a
   running broker, then the full `any` suite.
 * Static checks: `jq empty` and a panel-count check on the dashboard, YAML
   parsing on the Prometheus template, `python -m py_compile` on the test, and
   `git diff --check`.
 * Deployment: start the monitoring stack if Podman is available, confirm the
   storage metric on `/actuator/prometheus`, and open the provisioned dashboard.

## Out of scope

 * Refactoring the compute metrics query or publisher.
 * Broker-side percentage gauges.
 * Storage panels beyond the four raw panels and two percentage panels.
 * Alerting, recording rules, Grafana Cloud or retention changes.
 * OpenAPI schema, generated client, public REST API or database migration.
 * Changes to `docker/compose/calycopis-compose.yml`.
 * The unrelated working-tree change under `notes/zrq/`.

## Status

status: implemented
details: Implemented on branch
  `20261222-zrq-storage-pool-prometheus-metrics` from `bca70c9a`, merged in
  [PR #265](https://github.com/uksrc/Calycopis-broker/pull/265) at `4ad33f68`.
  The Java suite passes with 214 tests and 0 failures. A mock-profile broker was
  built and run from source in the development pod, and the Python `any mock`
  suite passes with 223 tests, including the compute and storage actuator
  metrics tests. A docker-profile broker was deployed in a separate pod with
  PostgreSQL, Prometheus and Grafana; the Python `test_docker_stress.py` suite
  completed 100/100 sessions with no failures. The storage gauge was confirmed
  on `/actuator/prometheus`, and the dashboard JSON, YAML templates, Python
  syntax and diff checks pass.

## AIMetrics

```text
AIMetrics: [
    {
    "interval": "2026-12-22T06:24:04/2026-12-22T09:40:01",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 100,
      "units": "%"
      }
    },
    {
    "timestamp": "2026-12-22T10:42:59",
    "name": "@deepseek-ai/dsh",
    "version": "0.2.2-rc.5",
    "model": "deepseek-v4.1-flash-1017",
    "contribution": {
      "value": 5,
      "units": "%"
      }
    }
  ]
```
