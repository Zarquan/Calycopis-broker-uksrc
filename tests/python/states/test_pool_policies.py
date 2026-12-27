#
# <meta:header>
#   <meta:licence>
#     Copyright (C) 2026 University of Manchester.
#
#     This information is free software: you can redistribute it and/or modify
#     it under the terms of the GNU General Public License as published by
#     the Free Software Foundation, either version 3 of the License, or
#     (at your option) any later version.
#
#     This information is distributed in the hope that it will be useful,
#     but WITHOUT ANY WARRANTY; without even the implied warranty of
#     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
#     GNU General Public License for more details.
#
#     You should have received a copy of the GNU General Public License
#     along with this software. If not, see <http://www.gnu.org/licenses/>.
#   </meta:licence>
# </meta:header>
#
# AIMetrics: [
#     {
#     "interval": "2026-11-18T14:55:00/2026-11-18T17:00:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.0-rc.2",
#     "model": "deepseek-v4.1-flash-1017",
#     "contribution": {
#       "value": 100,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-23T09:52:17/2026-12-23T10:28:27",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-v4.1-flash-1017",
#     "contribution": {
#       "value": 7,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-24T06:52:00/2026-12-24T07:40:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-flash",
#     "contribution": {
#       "value": 47,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-27T06:45:13/2026-12-27T07:14:23",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-flash",
#     "contribution": {
#       "value": 9,
#       "units": "%"
#       }
#     }
#   ]
#
#

"""
State tests for the choices a pool policy makes during booking.

These tests use the `database` fixture to check which pool an offered
reservation came from, because the offer response does not expose the pool.
They disable the seeded default pool so the routing is unambiguous, and
disable every pool they create before they finish.
"""

import uuid

from calycopis_adminapi_client.models import (
    AdminComputeAllocationCreate,
    AdminComputeMemoryCeilingPolicyCreate,
    AdminComputeMemoryFloorPolicyCreate,
    AdminComputePoolCreate,
    AdminComputePoolUpdate,
    AdminComputePolicyCreate,
)
from calycopis_openapi_client.models import (
    IvoaComponentMetadata,
    IvoaDockerImageSpec,
    IvoaExecutionRequest,
    IvoaOfferSetResponse,
    IvoaRequestedScheduleBlock,
    IvoaRequestedScheduleItem,
    IvoaSimpleComputeCores,
    IvoaSimpleComputeMemory,
    IvoaSimpleExecutionSessionPhase,
)
from calycopis_openapi_client.wrappers import (
    DockerContainer,
    SimpleComputeResource,
)

CANTLIEI_IMAGE = "ghcr.io/zarquan/heliophorus-cantliei:sha-831ee57"
CANTLIEI_DIGEST = "sha256:6e495692cc6f1cae2023f261f433d4691aa70b19416730f8301e45fbb74bc526"


def _default_pool(admin_client):
    """The default pool, which the startup seed creates."""
    for pool in admin_client.compute_pools.compute_pool_list():
        if pool.name == "default":
            return pool
    raise AssertionError("The seeded default pool is missing from the pool list")


def _create_pool(admin_client, name, priority):
    """Create an enabled pool at the given priority and return its identifier."""
    pool = admin_client.compute_pools.compute_pool_create(
        AdminComputePoolCreate(
            name=name,
            description="A pool for policy routing tests.",
        )
    )
    _set_pool(admin_client, str(pool.uuid), priority, True)
    return str(pool.uuid)


def _create_allocation(admin_client, pool_uuid, cores, memory):
    """Create an unbounded allocation for a pool."""
    admin_client.create_compute_allocation(
        pool_uuid,
        AdminComputeAllocationCreate(
            cores=cores,
            memory=memory,
        ),
    )


def _create_policy(admin_client, pool_uuid, policy: AdminComputePolicyCreate):
    """Create a policy for a pool."""
    admin_client.compute_policies.compute_pool_policy_create(
        pool_uuid,
        policy,
    )


def _set_pool(admin_client, pool_uuid, priority, enabled):
    """Set a pool's priority and enabled flag."""
    admin_client.compute_pools.compute_pool_update(
        pool_uuid,
        AdminComputePoolUpdate(
            kind="uri:compute-pool-update",
            priority=priority,
            enabled=enabled,
        ),
    )


def _request(memory: int) -> IvoaExecutionRequest:
    """A request for a fixed amount of memory in one block."""
    return IvoaExecutionRequest(
        executable=DockerContainer(
            meta=IvoaComponentMetadata(name="policy-routing-exec"),
            image=IvoaDockerImageSpec(
                locations=[CANTLIEI_IMAGE],
                digest=CANTLIEI_DIGEST,
            ),
            command=["5", "0"],
        ),
        compute=SimpleComputeResource(
            meta=IvoaComponentMetadata(name="policy-routing-compute"),
            cores=IvoaSimpleComputeCores(min=2, max=2),
            memory=IvoaSimpleComputeMemory(min=memory, max=memory),
        ),
        schedule=IvoaRequestedScheduleBlock(
            requested=IvoaRequestedScheduleItem(
                duration="PT300S",
                start=None,
            ),
        ),
    )


def _submit(client, memory: int) -> IvoaOfferSetResponse:
    """Submit a request and return its offer set."""
    response = client.submit_execution(_request(memory), follow_redirect=True)
    assert isinstance(response, IvoaOfferSetResponse), (
        f"Expected IvoaOfferSetResponse, got {type(response)}"
    )
    return response


def _reject_offers(client, response: IvoaOfferSetResponse) -> None:
    """Reject every offer in a YES response."""
    for offer in response.offers or []:
        client.set_session_phase(
            offer.meta.uuid,
            IvoaSimpleExecutionSessionPhase.REJECTED,
        )


def _offer_pools(response: IvoaOfferSetResponse, database) -> list:
    """The pool identifiers of every offered session, from the database."""
    pools = []
    for offer in response.offers or []:
        pools.append(str(database.reservation_pool(str(offer.meta.uuid))))
    return pools


def test_memory_floor_and_ceiling_route_to_the_right_pool(
    client,
    database,
    admin_client,
    clean_broker,
):
    """A floor sends large requests to one pool and a ceiling small ones to another."""
    default = _default_pool(admin_client)
    high_pool = None
    low_pool = None
    try:
        _set_pool(admin_client, str(default.uuid), default.priority, False)

        high_pool = _create_pool(admin_client, "policy-high-" + uuid.uuid4().hex, 1)
        _create_allocation(admin_client, high_pool, 64, 16)
        _create_policy(
            admin_client,
            high_pool,
            AdminComputeMemoryFloorPolicyCreate(
                kind="memory-floor",
                name="floor-8",
                minimum_memory=8,
            ),
        )

        low_pool = _create_pool(admin_client, "policy-low-" + uuid.uuid4().hex, 2)
        _create_allocation(admin_client, low_pool, 64, 4)
        _create_policy(
            admin_client,
            low_pool,
            AdminComputeMemoryCeilingPolicyCreate(
                kind="memory-ceiling",
                name="ceiling-4",
                maximum_memory=4,
            ),
        )

        large = _submit(client, 8)
        _reject_offers(client, large)
        assert large.result == "YES", f"Expected YES, got {large.result}"
        assert large.offers, "A large request should get an offer"
        assert set(_offer_pools(large, database)) == {high_pool}

        small = _submit(client, 2)
        _reject_offers(client, small)
        assert small.result == "YES", f"Expected YES, got {small.result}"
        assert small.offers, "A small request should get an offer"
        assert set(_offer_pools(small, database)) == {low_pool}

        middle = _submit(client, 6)
        _reject_offers(client, middle)
        assert middle.result == "NO", f"Expected NO, got {middle.result}"
        assert not middle.offers, "A request in the gap should get no offers"
        messages = middle.meta.messages or []
        declined = [
            message
            for message in messages
            if message.kind == "urn:compute-pool-declined"
        ]
        assert len(declined) == 2, (
            f"Both pools should record a decline, got {messages}"
        )
        assert any(
            message.kind.startswith("urn:compute-policy-")
            for message in messages
        ), f"A policy reason should be recorded, got {messages}"
    finally:
        _set_pool(admin_client, str(default.uuid), default.priority, True)
        if high_pool is not None:
            _set_pool(admin_client, high_pool, 1, False)
        if low_pool is not None:
            _set_pool(admin_client, low_pool, 2, False)


def test_priority_puts_the_lower_value_first(
    client,
    database,
    admin_client,
    clean_broker,
):
    """Two permissive pools bid, and the lower priority number comes first."""
    default = _default_pool(admin_client)
    first_pool = None
    second_pool = None
    try:
        _set_pool(admin_client, str(default.uuid), default.priority, False)

        first_pool = _create_pool(admin_client, "policy-first-" + uuid.uuid4().hex, 1)
        _create_allocation(admin_client, first_pool, 64, 16)
        second_pool = _create_pool(admin_client, "policy-second-" + uuid.uuid4().hex, 2)
        _create_allocation(admin_client, second_pool, 64, 16)

        response = _submit(client, 2)
        _reject_offers(client, response)
        assert response.result == "YES", f"Expected YES, got {response.result}"
        assert response.offers, "Both pools should produce offers"
        first = database.reservation_pool(str(response.offers[0].meta.uuid))
        assert str(first) == first_pool, (
            f"The first offer should come from the lower-priority pool "
            f"[{first_pool}], got [{first}]"
        )
    finally:
        _set_pool(admin_client, str(default.uuid), default.priority, True)
        if first_pool is not None:
            _set_pool(admin_client, first_pool, 1, False)
        if second_pool is not None:
            _set_pool(admin_client, second_pool, 2, False)
