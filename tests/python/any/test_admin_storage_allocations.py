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
#     "interval": "2026-11-28T04:50:00/2026-11-28T05:40:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.0-rc.2",
#     "model": "deepseek-v4.1-flash-1017",
#     "contribution": {
#       "value": 100,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-07T15:40:00/2026-12-07T16:25:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-v4.1-flash-1017",
#     "contribution": {
#       "value": 10,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-23T09:52:17/2026-12-23T10:28:27",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-v4.1-flash-1017",
#     "contribution": {
#       "value": 3,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-24T06:52:00/2026-12-24T07:40:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-flash",
#     "contribution": {
#       "value": 66,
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
Integration tests for the admin storage allocation endpoints.

The admin allocation API is generated from the Calycopis-adminapi schema.
These tests use the generated Python client for normal operations and raw
HTTP only for schema-invalid requests and the non-followed 303 redirect.
They cover the collection under a storage pool, the item by UUID, the authority
rules, the values the controller refuses, the startup fallback, and the guard
that keeps a pool from being left with less capacity than its live storage
reservations need.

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
    AdminStorageAllocationCreate,
    AdminStorageAllocationUpdate,
    AdminStoragePoolCreate,
)
from calycopis_conftest import raw_admin_request
from calycopis_openapi_client.models import (
    IvoaComponentMetadata,
    IvoaDockerImageSpec,
    IvoaExecutionRequest,
)
from calycopis_openapi_client.models.ivoa_simple_execution_session_phase import (
    IvoaSimpleExecutionSessionPhase,
)
from calycopis_openapi_client.wrappers import (
    DockerContainer,
    SimpleDataResource,
)


CANTLIEI_IMAGE = "ghcr.io/zarquan/heliophorus-cantliei:sha-831ee57"
CANTLIEI_DIGEST = "sha256:6e495692cc6f1cae2023f261f433d4691aa70b19416730f8301e45fbb74bc526"


# ---------------------------------------------------------------------------
# Helpers
# ---------------------------------------------------------------------------

def _pool_name() -> str:
    """A storage pool name that no other test run has used."""
    return "storage-alloc-pool-" + uuid.uuid4().hex[:12]


def _create_pool(admin_client, name: str, storage_class=None):
    """Create a storage pool and return its identifier and model."""
    request = AdminStoragePoolCreate(
        name=name,
        description="A pool for storage allocation tests.",
    )
    if storage_class is not None:
        request = AdminStoragePoolCreate(
            name=name,
            description="A pool for storage allocation tests.",
            storage_class=storage_class,
        )
    pool = admin_client.storage_pools.storage_pool_create(request)
    return pool.uuid, pool


def _create_allocation(
    admin_client,
    pool_uuid,
    size,
    start=None,
    end=None,
):
    """Create an allocation, follow its redirect, and return the allocation."""
    return admin_client.create_storage_allocation(
        pool_uuid,
        AdminStorageAllocationCreate(
            size=size,
            start=start,
            end=end,
        ),
    )


def _list_allocations(admin_client, pool_uuid):
    """Return the allocations of one pool."""
    return admin_client.storage_allocations.storage_pool_allocation_list(
        pool_uuid
    )


def _update_allocation(admin_client, allocation_uuid, size, start, end):
    """Update one allocation."""
    return admin_client.storage_allocations.storage_allocation_update(
        allocation_uuid,
        AdminStorageAllocationUpdate(
            kind="uri:storage-allocation-update",
            size=size,
            start=start,
            end=end,
        ),
    )


def _create_current_allocation(admin_client, pool_uuid, size):
    """Create an open-ended allocation that is already available."""
    return _create_allocation(
        admin_client,
        pool_uuid,
        size,
        start=datetime(1970, 1, 1, tzinfo=timezone.utc),
    )


def _pool_by_name(admin_client, name):
    """Return one of the seeded storage pools by name."""
    for pool in admin_client.storage_pools.storage_pool_list():
        if pool.name == name:
            return pool
    raise AssertionError(f"The seeded storage pool [{name}] is missing")


def _fallback_allocation(admin_client, pool_uuid):
    """Return the seeded fallback allocation of one pool."""
    for allocation in _list_allocations(admin_client, pool_uuid):
        if (
            allocation.size == 1024
            and allocation.start.timestamp() == 0
            and allocation.end is None
        ):
            return allocation
    raise AssertionError(f"No fallback allocation found in pool [{pool_uuid}]")


def _restore_fallback_allocation(admin_client, pool_uuid):
    """Restore the seeded fallback if a guard test removed it."""
    try:
        _fallback_allocation(admin_client, pool_uuid)
    except AssertionError:
        _create_current_allocation(admin_client, pool_uuid, 1024)


def _request_for_data(name: str, count: int) -> IvoaExecutionRequest:
    """A request whose auto-created storage reserves count GiB."""
    return IvoaExecutionRequest(
        executable=DockerContainer(
            meta=IvoaComponentMetadata(name=f"{name}-exec"),
            image=IvoaDockerImageSpec(
                locations=[CANTLIEI_IMAGE],
                digest=CANTLIEI_DIGEST,
            ),
            command=["5", "0"],
        ),
        data=[
            SimpleDataResource(
                meta=IvoaComponentMetadata(name=f"{name}-data-{index}"),
                location=f"https://example.org/data/{name}-{index}.fits",
            )
            for index in range(count)
        ],
    )


def _submit(client, request: IvoaExecutionRequest):
    """Submit a request and return the IvoaOfferSetResponse."""
    return client.submit_execution(request, follow_redirect=True)


def _reject_offers(client, response):
    """Reject every offer in a YES response."""
    for offer in response.offers:
        client.set_session_phase(
            offer.meta.uuid,
            IvoaSimpleExecutionSessionPhase.REJECTED,
        )
        client.wait_for_phase(
            offer.meta.uuid,
            {
                IvoaSimpleExecutionSessionPhase.REJECTED,
                IvoaSimpleExecutionSessionPhase.CANCELLED,
                IvoaSimpleExecutionSessionPhase.FAILED,
                IvoaSimpleExecutionSessionPhase.EXPIRED,
            },
            timeout=30.0,
            interval=1.0,
        )


def _wait_for_delete(admin_client, allocation_uuid):
    """Delete an allocation, allowing a moment for released storage to settle."""
    deadline = time.monotonic() + 10.0
    while True:
        try:
            admin_client.storage_allocations.storage_allocation_delete(
                allocation_uuid
            )
            return
        except ConflictException:
            if time.monotonic() >= deadline:
                raise AssertionError(
                    f"Storage allocation [{allocation_uuid}] remained live"
                )
            time.sleep(0.5)


# ---------------------------------------------------------------------------
# Startup fallback
# ---------------------------------------------------------------------------

def test_default_storage_pools_get_a_fallback_allocation(admin_client):
    """Both seeded storage pools carry the open-ended 1024 GiB fallback."""
    pools = {pool.name: pool for pool in admin_client.storage_pools.storage_pool_list()}
    for name in ("default-volume", "default-bind"):
        assert name in pools, f"The seeded pool [{name}] is missing from {list(pools)}"
        allocations = _list_allocations(admin_client, pools[name].uuid)
        seeded = [
            allocation
            for allocation in allocations
            if allocation.size == 1024
            and allocation.start.timestamp() == 0
            and allocation.end is None
        ]
        assert len(seeded) == 1, (
            f"The seeded pool [{name}] should hold exactly one fallback "
            f"allocation, got {allocations}"
        )


# ---------------------------------------------------------------------------
# Allocation CRUD
# ---------------------------------------------------------------------------

def test_create_allocation_redirects_to_its_details(admin_client):
    """Creating an allocation answers 303 with the item's Location."""
    pool_uuid, _ = _create_pool(admin_client, _pool_name())
    status, headers, body = raw_admin_request(
        "POST",
        f"/admin/pools/storage/{pool_uuid}/allocations",
        {
            "size": 8,
        },
        follow_redirects=False,
    )

    assert status == 303, f"Expected 303 See Other, got {status}: {body}"
    location = headers.get("Location", "")
    prefix = "/admin/allocations/storage/"
    assert location.startswith(prefix), (
        f"Expected Location to start with [{prefix}], got [{location}]"
    )
    allocation_uuid = uuid.UUID(location[len(prefix):])
    allocation = admin_client.storage_allocations.storage_allocation_select(
        allocation_uuid
    )
    assert allocation.pool == pool_uuid
    assert allocation.size == 8
    assert allocation.end is None


def test_create_allocation_carries_its_window(admin_client):
    """A created allocation keeps the declared start and end."""
    pool_uuid, _ = _create_pool(admin_client, _pool_name())
    start = datetime.now(timezone.utc).replace(microsecond=0)
    end = start + timedelta(hours=2)
    allocation = _create_allocation(
        admin_client,
        pool_uuid,
        4,
        start,
        end,
    )

    assert allocation.size == 4
    assert allocation.start == start
    assert allocation.end == end


def test_list_allocation_collection_returns_created_items(admin_client):
    """The pool's collection lists every allocation the pool holds."""
    pool_uuid, _ = _create_pool(admin_client, _pool_name())
    first = _create_current_allocation(admin_client, pool_uuid, 1)
    second = _create_current_allocation(admin_client, pool_uuid, 2)

    allocations = _list_allocations(admin_client, pool_uuid)
    identifiers = {allocation.uuid for allocation in allocations}
    assert identifiers == {first.uuid, second.uuid}


def test_update_allocation_changes_size_and_window(admin_client):
    """An update replaces the values returned by the item endpoint."""
    pool_uuid, _ = _create_pool(admin_client, _pool_name())
    allocation = _create_current_allocation(admin_client, pool_uuid, 1)
    end = datetime.now(timezone.utc).replace(microsecond=0) + timedelta(hours=1)

    updated = _update_allocation(
        admin_client,
        allocation.uuid,
        3,
        datetime(1970, 1, 1, tzinfo=timezone.utc),
        end,
    )
    assert updated.size == 3
    assert updated.end == end

    selected = admin_client.storage_allocations.storage_allocation_select(
        allocation.uuid
    )
    assert selected.size == 3


def test_delete_allocation_removes_it(admin_client):
    """Deleting an allocation answers 204 and the item becomes 404."""
    pool_uuid, _ = _create_pool(admin_client, _pool_name())
    allocation = _create_current_allocation(admin_client, pool_uuid, 1)

    admin_client.storage_allocations.storage_allocation_delete(allocation.uuid)

    with pytest.raises(NotFoundException):
        admin_client.storage_allocations.storage_allocation_select(
            allocation.uuid
        )


def test_bind_pool_supports_allocation_crud(admin_client):
    """The same allocation flow works on a BIND pool as on a VOLUME pool."""
    pool_uuid, pool = _create_pool(admin_client, _pool_name(), "BIND")
    assert pool.storage_class == "BIND"
    allocation = _create_current_allocation(admin_client, pool_uuid, 1)

    selected = admin_client.storage_allocations.storage_allocation_select(
        allocation.uuid
    )
    assert selected.size == 1

    end = datetime.now(timezone.utc).replace(microsecond=0) + timedelta(hours=1)
    updated = _update_allocation(
        admin_client,
        allocation.uuid,
        2,
        datetime(1970, 1, 1, tzinfo=timezone.utc),
        end,
    )
    assert updated.size == 2

    admin_client.storage_allocations.storage_allocation_delete(allocation.uuid)
    with pytest.raises(NotFoundException):
        admin_client.storage_allocations.storage_allocation_select(
            allocation.uuid
        )


def test_unknown_pool_and_allocation_are_not_found(admin_client):
    """An unknown pool or allocation answers 404."""
    missing = uuid.uuid4()
    with pytest.raises(NotFoundException):
        admin_client.storage_allocations.storage_pool_allocation_create(
            missing,
            AdminStorageAllocationCreate(size=1),
        )
    with pytest.raises(NotFoundException):
        admin_client.storage_allocations.storage_allocation_select(missing)


def test_malformed_identifiers_are_bad_requests():
    """A UUID that cannot be parsed answers 400."""
    status, _, body = raw_admin_request(
        "GET",
        "/admin/pools/storage/not-a-uuid/allocations",
    )
    assert status == 400, f"Expected 400 Bad Request, got {status}: {body}"
    status, _, body = raw_admin_request(
        "GET",
        "/admin/allocations/storage/not-a-uuid",
    )
    assert status == 400, f"Expected 400 Bad Request, got {status}: {body}"


@pytest.mark.parametrize(
    "body",
    [
        {},
        {"size": 0},
        {"size": -1},
        {"size": 1, "end": "1970-01-01T00:00:00Z"},
        {"size": 1, "start": "2026-12-02T00:00:00Z", "end": "2026-12-01T00:00:00Z"},
        {"size": 1, "start": "not-an-instant"},
    ],
)
def test_create_refuses_invalid_allocation_values(admin_client, body):
    """A creation with no usable size or window answers 400."""
    pool_uuid, _ = _create_pool(admin_client, _pool_name())
    status, _, response_body = raw_admin_request(
        "POST",
        f"/admin/pools/storage/{pool_uuid}/allocations",
        body,
    )
    assert status == 400, (
        f"Expected 400 Bad Request for {body}, got {status}: {response_body}"
    )


# ---------------------------------------------------------------------------
# Authority
# ---------------------------------------------------------------------------

def test_admin_allocation_endpoints_require_authentication(
    anonymous_admin_client,
    alice_admin_client,
):
    """Every allocation verb is 401 without credentials and 403 for a user."""
    missing = uuid.uuid4()
    update = AdminStorageAllocationUpdate(
        kind="uri:storage-allocation-update",
        size=1,
    )
    calls = [
        lambda client: client.storage_allocations.storage_allocation_select(missing),
        lambda client: client.storage_allocations.storage_allocation_update(
            missing,
            update,
        ),
        lambda client: client.storage_allocations.storage_allocation_delete(missing),
    ]
    for call in calls:
        with pytest.raises(UnauthorizedException):
            call(anonymous_admin_client)
        with pytest.raises(ForbiddenException):
            call(alice_admin_client)


# ---------------------------------------------------------------------------
# Over-commit guard
# ---------------------------------------------------------------------------

def test_delete_allocation_with_live_storage_is_refused(
    client,
    admin_client,
    clean_broker,
):
    """A delete that would leave live storage without capacity is refused."""
    pool = _pool_by_name(admin_client, "default-volume")
    allocation = _fallback_allocation(admin_client, pool.uuid)
    response = _submit(client, _request_for_data("delete-guard", 1))
    assert response.result == "YES", (
        f"Expected YES, got {response.result}. "
        f"Messages: {response.meta.messages if response.meta else 'none'}"
    )

    with pytest.raises(ConflictException):
        admin_client.storage_allocations.storage_allocation_delete(
            allocation.uuid
        )
    retained = admin_client.storage_allocations.storage_allocation_select(
        allocation.uuid
    )
    assert retained.size == 1024

    _reject_offers(client, response)
    _wait_for_delete(admin_client, allocation.uuid)
    _restore_fallback_allocation(admin_client, pool.uuid)


def test_delete_refused_when_overlapping_allocations_fall_below_demand(
    client,
    admin_client,
    clean_broker,
):
    """Two allocations may cover a demand that one of them cannot."""
    pool = _pool_by_name(admin_client, "default-volume")
    first = _fallback_allocation(admin_client, pool.uuid)
    extra = _create_current_allocation(admin_client, pool.uuid, 1)
    response = _submit(client, _request_for_data("overlap-guard", 2))
    assert response.result == "YES", (
        f"Expected YES, got {response.result}. "
        f"Messages: {response.meta.messages if response.meta else 'none'}"
    )

    with pytest.raises(ConflictException):
        admin_client.storage_allocations.storage_allocation_delete(first.uuid)
    retained = admin_client.storage_allocations.storage_allocation_select(
        first.uuid
    )
    assert retained.size == 1024

    _reject_offers(client, response)
    admin_client.storage_allocations.storage_allocation_delete(extra.uuid)


def test_shrinking_an_allocation_below_live_demand_is_refused(
    client,
    admin_client,
    clean_broker,
):
    """An update that cannot cover live storage is refused and leaves the row."""
    pool = _pool_by_name(admin_client, "default-volume")
    allocation = _fallback_allocation(admin_client, pool.uuid)
    response = _submit(client, _request_for_data("shrink-guard", 2))
    assert response.result == "YES", (
        f"Expected YES, got {response.result}. "
        f"Messages: {response.meta.messages if response.meta else 'none'}"
    )

    with pytest.raises(ConflictException):
        _update_allocation(
            admin_client,
            allocation.uuid,
            1,
            datetime(1970, 1, 1, tzinfo=timezone.utc),
            None,
        )
    retained = admin_client.storage_allocations.storage_allocation_select(
        allocation.uuid
    )
    assert retained.size == 1024

    _reject_offers(client, response)


def test_future_allocation_does_not_cover_current_demand(
    client,
    admin_client,
    clean_broker,
):
    """A future allocation is not supply for a reservation in the current block."""
    pool = _pool_by_name(admin_client, "default-volume")
    current = _fallback_allocation(admin_client, pool.uuid)
    future_start = datetime.now(timezone.utc).replace(microsecond=0) + timedelta(hours=1)
    future = _create_allocation(admin_client, pool.uuid, 2, future_start)
    response = _submit(client, _request_for_data("future-guard", 2))
    assert response.result == "YES", (
        f"Expected YES, got {response.result}. "
        f"Messages: {response.meta.messages if response.meta else 'none'}"
    )

    with pytest.raises(ConflictException):
        admin_client.storage_allocations.storage_allocation_delete(current.uuid)
    retained = admin_client.storage_allocations.storage_allocation_select(
        current.uuid
    )
    assert retained.size == 1024

    _reject_offers(client, response)
    admin_client.storage_allocations.storage_allocation_delete(future.uuid)


def test_ended_allocation_does_not_cover_current_demand(
    client,
    admin_client,
    clean_broker,
):
    """An allocation that has ended is not supply for a current reservation."""
    pool = _pool_by_name(admin_client, "default-volume")
    current = _fallback_allocation(admin_client, pool.uuid)
    now = datetime.now(timezone.utc).replace(microsecond=0)
    ended = _create_allocation(
        admin_client,
        pool.uuid,
        2,
        datetime(1970, 1, 1, tzinfo=timezone.utc),
        now - timedelta(minutes=5),
    )
    response = _submit(client, _request_for_data("ended-guard", 2))
    assert response.result == "YES", (
        f"Expected YES, got {response.result}. "
        f"Messages: {response.meta.messages if response.meta else 'none'}"
    )

    with pytest.raises(ConflictException):
        admin_client.storage_allocations.storage_allocation_delete(current.uuid)
    retained = admin_client.storage_allocations.storage_allocation_select(
        current.uuid
    )
    assert retained.size == 1024

    _reject_offers(client, response)
    admin_client.storage_allocations.storage_allocation_delete(ended.uuid)
