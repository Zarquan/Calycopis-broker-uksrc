<!--
  <meta:header>
    <meta:licence>
      Copyright (c) 2026, University of Manchester (http://www.manchester.ac.uk/)

      This information is free software: you can redistribute it and/or modify
      it under the terms of the GNU General Public License as published by
      the Free Software Foundation, either version 3 of the License, or
      (at your option) any later version.

      This information is distributed in the hope that it will be useful,
      but WITHOUT ANY WARRANTY; without even the implied warranty of
      MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
      GNU General Public License for more details.

      You should have received a copy of the GNU General Public License
      along with this software. If not, see <http://www.gnu.org/licenses/>.
    </meta:licence>
  </meta:header>

  AIMetrics: [
      {
      "interval": "2026-10-15T10:30:00/2026-10-15T17:00:00",
      "name": "@deepseek-ai/dsh",
      "version": "0.2.0-rc.2",
      "model": "deepseek-flash",
      "contribution": {
        "value": 100,
        "units": "%"
        }
      },
      {
      "interval": "2026-11-14T13:42:00/2026-11-14T13:44:00",
      "name": "@deepseek-ai/dsh",
      "version": "0.2.0-rc.2",
      "model": "deepseek-v4.1-flash-1017",
      "contribution": {
        "value": 5,
        "units": "%"
        }
      },
      {
      "interval": "2026-11-17T15:55:00/2026-11-17T18:30:00",
      "name": "@deepseek-ai/dsh",
      "version": "0.2.0-rc.2",
      "model": "deepseek-v4.1-flash-1017",
      "contribution": {
        "value": 20,
        "units": "%"
        }
      },
      {
      "interval": "2026-11-17T18:30:00/2026-11-17T18:50:00",
      "name": "@deepseek-ai/dsh",
      "version": "0.2.0-rc.2",
      "model": "deepseek-v4.1-flash-1017",
      "contribution": {
        "value": 5,
        "units": "%"
        }
      },
      {
      "interval": "2026-11-18T11:45:00/2026-11-18T12:05:00",
      "name": "@deepseek-ai/dsh",
      "version": "0.2.0-rc.2",
      "model": "deepseek-v4.1-flash-1017",
      "contribution": {
        "value": 2,
        "units": "%"
        }
      },
      {
      "interval": "2026-11-18T14:55:00/2026-11-18T17:00:00",
      "name": "@deepseek-ai/dsh",
      "version": "0.2.0-rc.2",
      "model": "deepseek-v4.1-flash-1017",
      "contribution": {
        "value": 20,
        "units": "%"
        }
      },
      {
      "interval": "2026-11-18T18:50:00/2026-11-18T20:30:00",
      "name": "@deepseek-ai/dsh",
      "version": "0.2.0-rc.2",
      "model": "deepseek-v4.1-flash-1017",
      "contribution": {
        "value": 5,
        "units": "%"
        }
      },
      {
      "interval": "2026-12-11T17:30:00/2026-12-11T20:00:00",
      "name": "@deepseek-ai/dsh",
      "version": "0.2.2-rc.5",
      "model": "deepseek-v4.1-flash-1017",
      "contribution": {
        "value": 20,
        "units": "%"
        }
      }]
-->

# The booking contract

What the broker promises about offer start times, availability windows and
resource reservations for compute and storage, and what a client should not
assume. This is the broker's behaviour; the OpenAPI schema defines the shape of
the request and response.

## An offer is a reservation

An offer is not a quotation. When the broker returns an offer it has already
reserved the resources for that offer's window, and the reservation is held
until the offer is accepted, rejected or expires. An offer that is never
accepted still holds its capacity while it is `OFFERED`, so a client that
abandons offers delays other clients. Offers expire after a configurable
timeout, 300 seconds by default (`calycopis.broker.timing.session.EXPIRED`).

## Reservations belong to a pool

Every offer belongs to exactly one compute pool, and the reservation built from
it records that pool. The request path asks every enabled pool, in ascending
priority order and then by name and UUID, and merges the offers they make.

A pool with no policies accepts every request. Each policy can accept or
decline, and a pool accepts only when all of its policies accept. The supported
policy kinds are a memory floor, a memory ceiling, an owner username allowlist,
and a UTC time window. A decline adds an INFO message naming the pool and policy
to the offer set, followed by the policy's reasons, and stops that pool before
it runs its booking query. A request that every enabled pool declines is `NO`,
and those messages explain why.

A pool exposes its live reservations for the current offer lifecycle, which
excludes terminal and initial sessions. `SimpleComputeResourcePool.makeOffers`
takes a booking criteria and a query handler, applies the pool's policies,
scopes the booking query to that pool, and stamps every offer it returns with
the pool. The query counts only reservations made from the same pool, so
capacity consumed in one pool does not reduce the offers of another. The offer
and response shapes are unchanged.

The offer factory merges the offers from the accepted pools, applies the
requested-start clamp and ended-offer filter once, sorts the merged list by
offer start, and caps it at the effective request limit. If no pool is enabled,
the response is `NO` with an INFO message of type
`urn:no-enabled-compute-pools`.


## Storage reservations

A storage offer is a reservation too. It holds capacity in one storage pool,
for one storage class, over one interval. The interval is the whole storage
window: preparation, the available window and the release tail. It is derived
from the compute candidate and the data resources, not searched as a free
interval.

A storage reservation records:

* the pool it was booked from;
* the storage class it serves;
* the requested size range;
* the offered size range;
* the lifecycle schedule of its preparation, availability and release.

The response still presents storage as a storage resource. The pool, class,
sizes and schedule are additions to the existing storage entity, not a new
response shape.

## Storage classes and default pools

There are two storage classes:

| Class | Used for | Behaviour |
|---|---|---|
| `VOLUME` | explicit storage and auto-created storage for `http(s)` data. | Broker-managed storage. |
| `BIND` | auto-created storage for `file://` data. | Host-path-backed storage. Capacity is accounting-only. |

A storage pool serves exactly one class. The request path selects the class
from each storage result and asks enabled pools of that class only.

The broker seeds two default storage pools:

* `default-volume`, class `VOLUME`;
* `default-bind`, class `BIND`.

They exist whether or not `config/pools.yaml` names them. A declaration for a
default pool can set its description, priority and enabled flag, but its class
is forced by its name. A non-default pool with no class defaults to `VOLUME`;
an unknown class is rejected by the bootstrap.

Storage pools are asked in ascending priority, then name, then UUID. A pool
with no policies accepts every request for its class. The storage policy kinds
are `size-floor`, `size-ceiling`, `owner` and `time-window`, with the same
accept-all-policies rule as compute pools.

## Storage allocations

Storage capacity comes from storage allocations. Each allocation belongs to one
pool and supplies a size in GiB from a start instant, optionally to an end
instant. An allocation with no end is open ended.

A pool that declares no allocation gets one open-ended fallback allocation of
1024 GiB from the bootstrap. There is no separate global storage capacity
setting.

The same 60-second grid and the same live-session phases used by compute are
used by storage. A storage allocation write is refused if any block held by a
live reservation would be left with less supply than the reservation asks for.
The check and the write run in the storage booking transaction under the
storage advisory lock.

## The storage invariant

For every storage pool and every block, the pool's supply is the sum of its
allocations covering that block. The pool's demand is the sum of its live
storage reservations covering that block. Supply must be at least demand.

A storage reservation counts as live while its session phase is one of the
live phases used by the booking query. Terminal and initial sessions do not
count. A reservation rejected during the provisional pipeline stops counting
because its session becomes `REJECTED`.

Storage and compute have separate capacity, separate SQL and separate
resource-type advisory locks. They share the block grid and the hull arithmetic,
not the capacity table.

Bind reservations follow the same invariant, but bind capacity is
accounting-only. No real host directory is allocated or managed by the broker.
A bind-specific pool class can add real host-path handling later without
changing the pipeline or the response shape.

## The provisional compute-and-storage pipeline

An offer-set request is built in three stages:

1. **Provisional compute.** Generate compute offers and commit a candidate
   session and its compute reservation for each one, under the compute
   resource-type lock.
2. **Provisional storage.** For each candidate and each storage result, derive
   the storage window, ask enabled pools of the result's class for an offer, and
   book a storage reservation from the first offer. Each storage reservation is
   flushed before the next one, so a candidate cannot over-commit itself. This
   runs under the storage resource-type lock, in a separate transaction.
3. **Confirmation.** Select the complete candidates in a separate transaction,
   sort them by compute start, cap them at the request limit, reject the
   unselected candidates and set the final result.

Every candidate gets an expiry request before later entity builds. If a stage
fails, the candidate is rejected or expires and its reservations stop being
live. Accepting one offer rejects its siblings and schedules their component
releases.

The direct execution path runs the same pipeline with one candidate.

A storage candidate is rejected when:

* no enabled pool serves the result's class (`urn:no-enabled-storage-pool`);
* the pools exist but none has capacity for the interval
  (`urn:storage-capacity-unavailable`);
* the offer interval does not cover the required window
  (`urn:storage-window-mismatch`);
* data preparation cannot be scheduled before it is needed
  (`urn:data-prepare-scheduling`);
* storage preparation cannot be scheduled before it is needed
  (`urn:storage-prepare-scheduling`);
* storage cannot be held long enough through release
  (`urn:storage-release-scheduling`).

## The booking grid

The broker books in blocks of 60 seconds. A booking query searches a two hour
range (120 blocks) forwards from the requested start, and compares the free
blocks it finds against the supply of the pool it books against. The supply is
the sum of that pool's allocations covering the block: an allocation covers
every block from its start up to the block containing its end, and an
allocation with no end is open ended. A pool that declares no allocations gets
one open-ended allocation from the bootstrap fallback: 256 cores and 256 GiB.
There is no separate global capacity setting and no global limit beside the
pool's own allocations.

Storage uses the same grid and the same live-session phases. Storage and compute
keep separate booking and allocation SQL, because they sum different dimension
columns and join different reservation tables. The storage query is scoped to
the pool named by the storage result, so a reservation in one pool does not
consume another pool's capacity.

The same grid and the same live-session phases are used when an allocation is
created, updated or deleted. The write is refused if any block held by a live
reservation would be left with less supply than the reservation asks for. The
check and the write run in the booking transaction under the resource-type
advisory lock, so an allocation change cannot commit against a stale view of the
reservations.

The search also reads the blocks around the requested window, because a new
offer's preparation and release are part of its reservation. That does not make
the broker offer a start before the requested window: the extra blocks let it
hold the preparation while still offering the block that contains the requested
start, and let it hold the release after the last offered start.

That grid is the broker's own. Clients see exact instants and durations, not
block indices.

## The requested start interval

`requestedScheduleBlock.requested.start` is an ISO 8601 interval, and it means
**the window in which the client will accept a start**. `duration` is the
minimum duration the client needs.

* If no start interval is given, the broker uses `[now + prepare, +2h]`, where
  `prepare` is the time the platform needs before the resource is available.
* If the window begins before the broker can start, it is **clamped forward** to
  the earliest start the platform can offer. The rest of the window is honoured,
  and the response carries an informational message.
* If the window **ends** before the broker can start, then no offer can start
  inside it. The response is `result: NO` with no offers, and an error message
  saying so. This is a valid request that this platform cannot meet, not a
  malformed one.

Only starts inside the window are offered. A narrow window combined with a long
duration may therefore produce no offers at all, because a free run long enough
may only exist outside the window.

## Offer start times are best effort

The start of an offer is the earliest time the resource can be prepared and is
free. For an immediate request that is the block containing the current time,
when the capacity is there — the broker no longer rounds up to the next block
boundary ([#154](https://github.com/uksrc/Calycopis-broker/issues/154)).

It is **best effort, not a guarantee**. Capacity is finite, so under contention
only the requests that fit in the current block's remaining capacity start
immediately; later ones are offered the next free run, which is the boundary
they would have been given before. There is no way to promise a zero delay to
everyone at once.

## Availability windows are not block aligned

* The **start** is an exact instant: the requested start, or the request's
  arrival plus the preparation time. It is not necessarily on a minute boundary.
* The **end** is always a block boundary, so the offered duration is usually not
  a whole number of minutes.
* The offered **duration is at least the requested duration**. When the start is
  clamped forward the offer is shortened, so the booking query adds one
  compensation block to the free run it requires.

Do not assume whole minutes, whole blocks, or that the start equals the
requested start.

## The reservation is wider than the availability window

The server holds the resources for longer than `available` shows: preparation
begins before the availability window, and releasing runs after it. A client
that needs to reason about actual occupancy should allow for both. The
availability window is what the offer advertises, not the full extent of the
reservation. See [#158](https://github.com/uksrc/Calycopis-broker/issues/158)
for the work on making that explicit.

The broker books a new offer only where its **whole** reservation fits: the
preparation before the availability window, the availability window itself, and
the release after it. An offer therefore cannot prepare inside another
session's release, and its own release cannot fall inside another session's
preparation. Because the check is in whole blocks, back-to-back reservations
need the blocks their preparation and release touch to be free, and the
advertised capacity is correspondingly lower than a check of the availability
window alone would suggest. For the current platform timing (one second of
preparation and a fifteen second release tail) that is one block at each end of
the reservation. The release tail is still a fixed 10 s window starting 5 s
after availability, rather than the validator's release duration; using the
validator value would move every stored window, so it is tracked separately in
[#201](https://github.com/uksrc/Calycopis-broker/issues/201).

## Results and messages

* `result: YES` — at least one offer is included.
* `result: NO` — no offer meets the criteria. The offers list is empty, and the
  response messages explain why.

Messages to look for on the offer set:

| Type | Meaning |
|---|---|
| `urn:start-interval-clamped` | The requested window began before the platform could start, so it was clamped forward. |
| `urn:start-interval-past` | The requested window ended before the platform could start, so no offer can start inside it. |
| `urn:no-enabled-storage-pool` | No enabled storage pool serves the class the storage result needs. |
| `urn:storage-capacity-unavailable` | Storage pools of the class exist, but none has capacity for the required interval. |
| `urn:storage-window-mismatch` | The storage offer does not cover the required storage window. |
| `urn:data-prepare-scheduling` | The data cannot be prepared before it is needed. |
| `urn:storage-prepare-scheduling` | Storage cannot be prepared before it is needed. |
| `urn:storage-release-scheduling` | Storage cannot be held long enough through release. |

## Related

* [#156](https://github.com/uksrc/Calycopis-broker/issues/156) — the behaviour this document records
* [#154](https://github.com/uksrc/Calycopis-broker/issues/154) — zero delay start times
* [#158](https://github.com/uksrc/Calycopis-broker/issues/158) — the reservation window across preparing, available and releasing
* [#169](https://github.com/uksrc/Calycopis-broker/issues/169) — booking across resource types
* [#78](https://github.com/uksrc/Calycopis-broker/issues/78) — storage resource pools
* [#216](https://github.com/uksrc/Calycopis-broker/issues/216) — shared resource pool abstraction
* [PR #245](https://github.com/uksrc/Calycopis-broker/pull/245) — the provisional compute-and-storage pipeline
* [PR #246](https://github.com/uksrc/Calycopis-broker/pull/246) — confirmation, release and concurrency hardening
* [PR #247](https://github.com/uksrc/Calycopis-broker/pull/247) — shared resource pool abstraction
