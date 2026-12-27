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
#     along with this program.  If not, see <http://www.gnu.org/licenses/>.
#   </meta:licence>
# </meta:header>
#
# AIMetrics: [
#     {
#     "interval": "2026-11-17T15:55:00/2026-11-17T18:30:00",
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
#       "value": 2,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-24T06:52:00/2026-12-24T07:40:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-flash",
#     "contribution": {
#       "value": 70,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-27T06:45:13/2026-12-27T07:14:23",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-flash",
#     "contribution": {
#       "value": 4,
#       "units": "%"
#       }
#     }
#   ]
#
#

"""
Integration tests for the admin compute allocation endpoints.

The admin allocation API is generated from the Calycopis-adminapi schema.
These tests use the generated Python client for normal operations and raw
HTTP only for schema-invalid requests and the non-followed 303 redirect.
They cover the collection under a pool, the item by UUID, the authority rules,
the values the controller refuses, and the effect allocations have on the
available supply.

Requires:
  - A running Calycopis broker.
  - The admin credentials from admin.yaml, which conftest reads.
  - The test identities seeded by conftest.py.
"""

import time
import uuid
from datetime import datetime, timedelta, timezone

import pytest

from calycopis_adminapi_client.exceptions import (
    ConflictException,
    ForbiddenException,
    NotFoundException,
    UnauthorizedException,
)
from calycopis_adminapi_client.models import (
    AdminComputeAllocationCreate,
    AdminComputeAllocationUpdate,
    AdminComputePoolCreate,
)
from calycopis_conftest import raw_admin_request
from calycopis_openapi_client.models import (
    IvoaComponentMetadata,
    IvoaDockerImageSpec,
    IvoaExecutionRequest,
    IvoaRequestedScheduleBlock,
    IvoaRequestedScheduleItem,
    IvoaSimpleComputeCores,
    IvoaSimpleComputeMemory,
)
from calycopis_openapi_client.models.ivoa_simple_execution_session_phase import (
    IvoaSimpleExecutionSessionPhase,
)
from calycopis_openapi_client.wrappers import (
    DockerContainer,
    SimpleComputeResource,
)


CANTLIEI_IMAGE = "ghcr.io/zarquan/heliophorus-cantliei:sha-831ee57"
CANTLIEI_DIGEST = "sha256:6e495692cc6f1cae2023f261f433d4691aa70b19416730f8301e45fbb74bc526"


# ---------------------------------------------------------------------------
# Helpers
# ---------------------------------------------------------------------------

def _pool_name() -> str:
    """A pool name that no other test run has used."""
    return "alloc-pool-" + uuid.uuid4().hex[:12]


def _create_pool(admin_client, name: str):
    """Create a pool and return its identifier."""
    return admin_client.compute_pools.compute_pool_create(
        AdminComputePoolCreate(
            name=name,
            description="A pool for allocation tests.",
        )
    ).uuid


def _default_pool(admin_client):
    """The default pool, which the startup seed creates."""
    for pool in admin_client.compute_pools.compute_pool_list():
        if pool.name == "default":
            return pool
    raise AssertionError("The seeded default pool is missing from the pool list")


def _create_allocation(
    admin_client,
    pool_uuid,
    cores,
    memory,
    start=None,
    end=None,
):
    """Create an allocation, follow its redirect, and return the allocation."""
    return admin_client.create_compute_allocation(
        pool_uuid,
        AdminComputeAllocationCreate(
            cores=cores,
            memory=memory,
            start=start,
            end=end,
        ),
    )


def _resize_allocation(admin_client, identifier, cores, memory, start, end):
    """Change an allocation's sizes and window."""
    return admin_client.compute_allocations.compute_allocation_update(
        identifier,
        AdminComputeAllocationUpdate(
            kind="uri:compute-allocation-update",
            cores=cores,
            memory=memory,
            start=start,
            end=end,
        ),
    )


def _seeded_allocation(allocations):
    """Find the single open-ended allocation the startup seed created."""
    seeded = [
        allocation
        for allocation in allocations
        if allocation.start.timestamp() == 0
        and allocation.end is None
    ]
    assert len(seeded) == 1, (
        f"The default pool should hold exactly one seeded allocation, got {allocations}"
    )
    return seeded[0]


def _request_with_compute(name: str, cores: int, memory: int) -> IvoaExecutionRequest:
    """A request that asks for a fixed number of cores and GiB."""
    return IvoaExecutionRequest(
        executable=DockerContainer(
            meta=IvoaComponentMetadata(name=f"{name}-exec"),
            image=IvoaDockerImageSpec(
                locations=[CANTLIEI_IMAGE],
                digest=CANTLIEI_DIGEST,
            ),
            command=["5", "0"],
        ),
        compute=SimpleComputeResource(
            meta=IvoaComponentMetadata(name=f"{name}-compute"),
            cores=IvoaSimpleComputeCores(min=cores, max=cores),
            memory=IvoaSimpleComputeMemory(min=memory, max=memory),
        ),
        schedule=IvoaRequestedScheduleBlock(
            requested=IvoaRequestedScheduleItem(
                duration="PT300S",
                start=None,
            ),
        ),
    )


def _reject_offers(client, response):
    """Reject every offer in a YES response, not only the first one."""
    for offer in response.offers:
        client.set_session_phase(
            offer.meta.uuid,
            IvoaSimpleExecutionSessionPhase.REJECTED,
        )


def _first_offer_uuid(response):
    """The session UUID of the first offer, or None if there is no offer."""
    if response.result != "YES" or not response.offers:
        return None
    return response.offers[0].meta.uuid


# ---------------------------------------------------------------------------
# Allocation CRUD
# ---------------------------------------------------------------------------

def test_create_allocation_redirects_to_its_details(admin_client):
    """Creating an allocation answers 303 with the item's Location."""
    pool = _create_pool(admin_client, _pool_name())
    status, headers, body = raw_admin_request(
        "POST",
        f"/admin/pools/compute/{pool}/allocations",
        {
            "cores": 8,
            "memory": 16,
        },
        follow_redirects=False,
    )

    assert status == 303, f"Expected 303 See Other, got {status}: {body}"
    location = headers.get("Location", "")
    prefix = "/admin/allocations/compute/"
    assert location.startswith(prefix), (
        f"Expected a Location under [{prefix}], got [{location}]"
    )
    identifier = uuid.UUID(location[len(prefix):])

    payload = admin_client.compute_allocations.compute_allocation_select(identifier)
    assert payload.uuid == identifier
    assert payload.pool == pool
    assert payload.cores == 8
    assert payload.memory == 16
    assert payload.end is None


def test_list_contains_the_seeded_allocation(admin_client):
    """The default pool has the allocation the startup seed created."""
    default = _default_pool(admin_client)
    allocations = admin_client.compute_allocations.compute_pool_allocation_list(
        default.uuid
    )
    seeded = _seeded_allocation(allocations)
    assert seeded.pool == default.uuid
    assert seeded.cores > 0
    assert seeded.memory > 0


def test_update_allocation(admin_client):
    """A created allocation can be resized, and the new values are stored."""
    pool = _create_pool(admin_client, _pool_name())
    created = _create_allocation(admin_client, pool, 8, 16)
    start = datetime(2026, 12, 1, tzinfo=timezone.utc)

    payload = _resize_allocation(
        admin_client,
        created.uuid,
        4,
        8,
        start,
        None,
    )

    assert payload.cores == 4
    assert payload.memory == 8
    assert payload.start == start


def test_delete_allocation(admin_client):
    """Deleting an allocation answers 204, and it is gone."""
    pool = _create_pool(admin_client, _pool_name())
    created = _create_allocation(admin_client, pool, 8, 16)

    admin_client.compute_allocations.compute_allocation_delete(created.uuid)

    with pytest.raises(NotFoundException):
        admin_client.compute_allocations.compute_allocation_select(created.uuid)


def test_unknown_pool_is_404(admin_client):
    """A collection request for a pool that does not exist is refused."""
    with pytest.raises(NotFoundException):
        admin_client.compute_allocations.compute_pool_allocation_list(
            uuid.uuid4()
        )


def test_malformed_pool_uuid_is_400():
    """A collection request for a non-UUID pool identifier is refused."""
    status, _, body = raw_admin_request(
        "GET",
        "/admin/pools/compute/not-a-uuid/allocations",
    )
    assert status == 400, f"Expected 400 Bad Request, got {status}: {body}"


def test_unknown_allocation_is_404(admin_client):
    """An item request for an allocation that does not exist is refused."""
    with pytest.raises(NotFoundException):
        admin_client.compute_allocations.compute_allocation_select(uuid.uuid4())


def test_malformed_allocation_uuid_is_400():
    """An item request for a non-UUID allocation identifier is refused."""
    status, _, body = raw_admin_request(
        "GET",
        "/admin/allocations/compute/not-a-uuid",
    )
    assert status == 400, f"Expected 400 Bad Request, got {status}: {body}"


@pytest.mark.parametrize(
    "body",
    [
        {},
        {"cores": 8},
        {"memory": 8},
        {"cores": 0, "memory": 8},
        {"cores": -1, "memory": 8},
        {"cores": 8, "memory": 0},
        {"cores": 8, "memory": -1},
        {"cores": 8, "memory": 8, "end": "2026-12-01T00:00:00Z", "start": "2026-12-03T00:00:00Z"},
    ],
    ids=[
        "missing-both",
        "missing-memory",
        "missing-cores",
        "zero-cores",
        "negative-cores",
        "zero-memory",
        "negative-memory",
        "end-before-start",
    ],
)
def test_invalid_allocation_is_400(admin_client, body):
    """An allocation without positive sizes, or with an impossible window, is refused."""
    pool = _create_pool(admin_client, _pool_name())
    status, _, response = raw_admin_request(
        "POST",
        f"/admin/pools/compute/{pool}/allocations",
        body,
    )

    assert status == 400, f"Expected 400 Bad Request, got {status}: {response}"


# ---------------------------------------------------------------------------
# Authority
# ---------------------------------------------------------------------------

def test_unauthenticated_request_is_401(anonymous_admin_client):
    """Every allocation verb refuses a request with no credentials."""
    pool = uuid.uuid4()
    unknown = uuid.uuid4()
    calls = [
        lambda: anonymous_admin_client.compute_allocations.compute_pool_allocation_list(pool),
        lambda: anonymous_admin_client.compute_allocations.compute_pool_allocation_create(
            pool,
            AdminComputeAllocationCreate(cores=1, memory=1),
        ),
        lambda: anonymous_admin_client.compute_allocations.compute_allocation_select(unknown),
        lambda: anonymous_admin_client.compute_allocations.compute_allocation_update(
            unknown,
            AdminComputeAllocationUpdate(
                kind="uri:compute-allocation-update",
                cores=1,
                memory=1,
            ),
        ),
        lambda: anonymous_admin_client.compute_allocations.compute_allocation_delete(unknown),
    ]
    for call in calls:
        with pytest.raises(UnauthorizedException):
            call()


def test_local_identity_is_403(alice_admin_client):
    """Every allocation verb refuses a local identity that is not the admin."""
    pool = uuid.uuid4()
    unknown = uuid.uuid4()
    calls = [
        lambda: alice_admin_client.compute_allocations.compute_pool_allocation_list(pool),
        lambda: alice_admin_client.compute_allocations.compute_pool_allocation_create(
            pool,
            AdminComputeAllocationCreate(cores=1, memory=1),
        ),
        lambda: alice_admin_client.compute_allocations.compute_allocation_select(unknown),
        lambda: alice_admin_client.compute_allocations.compute_allocation_update(
            unknown,
            AdminComputeAllocationUpdate(
                kind="uri:compute-allocation-update",
                cores=1,
                memory=1,
            ),
        ),
        lambda: alice_admin_client.compute_allocations.compute_allocation_delete(unknown),
    ]
    for call in calls:
        with pytest.raises(ForbiddenException):
            call()


# ---------------------------------------------------------------------------
# Supply and over-commit
# ---------------------------------------------------------------------------

def test_supply_comes_from_the_default_allocation(client, admin_client, clean_broker):
    """Shrinking the default allocation removes offers, and restoring it brings them back."""
    default = _default_pool(admin_client)
    allocations = admin_client.compute_allocations.compute_pool_allocation_list(
        default.uuid
    )
    allocation = _seeded_allocation(allocations)
    others = [
        candidate
        for candidate in allocations
        if candidate.uuid != allocation.uuid
    ]

    removed = []
    for other in others:
        admin_client.compute_allocations.compute_allocation_delete(other.uuid)
        removed.append(other)

    response = None
    try:
        _resize_allocation(
            admin_client,
            allocation.uuid,
            1,
            1,
            allocation.start,
            allocation.end,
        )
        response = client.submit_execution(
            _request_with_compute("alloc-small", 4, 4),
            follow_redirect=True,
        )
        assert response.result == "NO", (
            "A request for 4 cores must not be offered from a 1 core allocation. "
            f"Messages: {response.meta.messages if response.meta else 'none'}"
        )

        _resize_allocation(
            admin_client,
            allocation.uuid,
            256,
            256,
            allocation.start,
            allocation.end,
        )
        response = client.submit_execution(
            _request_with_compute("alloc-restored", 4, 4),
            follow_redirect=True,
        )
        assert response.result == "YES", (
            "The restored allocation must supply offers again. "
            f"Messages: {response.meta.messages if response.meta else 'none'}"
        )
    finally:
        if response is not None:
            _reject_offers(client, response)
        _resize_allocation(
            admin_client,
            allocation.uuid,
            allocation.cores,
            allocation.memory,
            allocation.start,
            allocation.end,
        )
        for other in removed:
            _create_allocation(
                admin_client,
                default.uuid,
                other.cores,
                other.memory,
                other.start,
                other.end,
            )


def test_future_and_ended_allocations_do_not_supply_the_current_block(
    client,
    admin_client,
    clean_broker,
):
    """An allocation that has not started, or has ended, does not add supply now."""
    default = _default_pool(admin_client)
    allocation = _seeded_allocation(
        admin_client.compute_allocations.compute_pool_allocation_list(default.uuid)
    )

    now = datetime.now(timezone.utc)
    tomorrow = now + timedelta(days=1)
    yesterday = now - timedelta(days=1)

    created = []
    response = None
    try:
        _resize_allocation(
            admin_client,
            allocation.uuid,
            1,
            1,
            allocation.start,
            allocation.end,
        )

        for start, end in (
            (tomorrow, None),
            (allocation.start, yesterday),
        ):
            allocation_created = _create_allocation(
                admin_client,
                default.uuid,
                256,
                256,
                start,
                end,
            )
            created.append(allocation_created)

        response = client.submit_execution(
            _request_with_compute("alloc-window", 4, 4),
            follow_redirect=True,
        )
        assert response.result == "NO", (
            "Allocations outside the current block must not supply the request. "
            f"Messages: {response.meta.messages if response.meta else 'none'}"
        )

        _resize_allocation(
            admin_client,
            allocation.uuid,
            256,
            256,
            allocation.start,
            allocation.end,
        )
        response = client.submit_execution(
            _request_with_compute("alloc-window-restored", 4, 4),
            follow_redirect=True,
        )
        assert response.result == "YES", (
            "The restored allocation must supply offers again. "
            f"Messages: {response.meta.messages if response.meta else 'none'}"
        )
    finally:
        if response is not None:
            _reject_offers(client, response)
        _resize_allocation(
            admin_client,
            allocation.uuid,
            allocation.cores,
            allocation.memory,
            allocation.start,
            allocation.end,
        )
        for created_allocation in created:
            admin_client.compute_allocations.compute_allocation_delete(
                created_allocation.uuid
            )


def test_delete_below_a_live_reservation_is_409(client, admin_client, clean_broker):
    """A delete that would leave a live reservation uncovered is refused."""
    pool = _create_pool(admin_client, _pool_name())
    allocation = _create_allocation(admin_client, pool, 8, 8)

    response = None
    try:
        response = client.submit_execution(
            _request_with_compute("alloc-delete-overcommit", 4, 4),
            follow_redirect=True,
        )
        offer_uuid = _first_offer_uuid(response)
        assert offer_uuid is not None, (
            "The offer used to hold a reservation was not created. "
            f"Messages: {response.meta.messages if response.meta else 'none'}"
        )

        with pytest.raises(ConflictException):
            admin_client.compute_allocations.compute_allocation_delete(
                allocation.uuid
            )
        retained = admin_client.compute_allocations.compute_allocation_select(
            allocation.uuid
        )
        assert retained.cores == 8, f"The refused allocation changed: {retained}"
    finally:
        if response is not None:
            _reject_offers(client, response)
        deadline = time.time() + 10
        while True:
            try:
                admin_client.compute_allocations.compute_allocation_delete(
                    allocation.uuid
                )
                break
            except ConflictException:
                if time.time() > deadline:
                    raise AssertionError("Failed to delete the test allocation")
                time.sleep(0.5)


def test_shrinking_below_a_live_reservation_is_409(client, admin_client, clean_broker):
    """An update that would leave a live reservation uncovered is refused."""
    default = _default_pool(admin_client)
    allocations = admin_client.compute_allocations.compute_pool_allocation_list(
        default.uuid
    )
    allocation = _seeded_allocation(allocations)
    removed = []
    for other in allocations:
        if other.uuid == allocation.uuid:
            continue
        admin_client.compute_allocations.compute_allocation_delete(other.uuid)
        removed.append(other)

    response = None
    try:
        _resize_allocation(
            admin_client,
            allocation.uuid,
            256,
            256,
            allocation.start,
            allocation.end,
        )
        response = client.submit_execution(
            _request_with_compute("alloc-overcommit", 4, 4),
            follow_redirect=True,
        )
        offer_uuid = _first_offer_uuid(response)
        assert offer_uuid is not None, (
            "The offer used to hold a reservation was not created. "
            f"Messages: {response.meta.messages if response.meta else 'none'}"
        )

        with pytest.raises(ConflictException):
            _resize_allocation(
                admin_client,
                allocation.uuid,
                1,
                1,
                allocation.start,
                allocation.end,
            )
        retained = admin_client.compute_allocations.compute_allocation_select(
            allocation.uuid
        )
        assert retained.cores == 256, f"The refused allocation changed: {retained}"
    finally:
        if response is not None:
            _reject_offers(client, response)
        _resize_allocation(
            admin_client,
            allocation.uuid,
            allocation.cores,
            allocation.memory,
            allocation.start,
            allocation.end,
        )
        for other in removed:
            _create_allocation(
                admin_client,
                default.uuid,
                other.cores,
                other.memory,
                other.start,
                other.end,
            )
