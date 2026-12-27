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
#     "interval": "2026-12-07T19:30:00/2026-12-07T20:00:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-v4.1-flash-1017",
#     "contribution": {
#       "value": 100,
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
#       "value": 10,
#       "units": "%"
#       }
#     }
#   ]
#
#

"""
Integration tests for the admin storage pool priority, enabled flag and policy
endpoints.

The admin policy API is generated from the Calycopis-adminapi schema.
These tests use the generated Python client for normal operations and raw
HTTP only for schema-invalid requests.
They cover the pool update, the policy collection under a pool, the individual
policy, the values the controller refuses, and the authority rules.

Requires:
  - A running Calycopis broker.
  - The admin credentials from admin.yaml, which conftest reads.
  - The test identities seeded by conftest.py.
"""

import uuid

import pytest

from calycopis_adminapi_client.exceptions import (
    BadRequestException,
    ConflictException,
    ForbiddenException,
    NotFoundException,
    UnauthorizedException,
)
from calycopis_adminapi_client.models import (
    AdminStoragePoolCreate,
    AdminStoragePoolUpdate,
    AdminStorageSizeCeilingPolicyCreate,
    AdminStorageSizeFloorPolicyCreate,
    AdminStorageSizeFloorPolicyUpdate,
)
from calycopis_conftest import raw_admin_request


def _pool_name() -> str:
    """A storage pool name that no other test run has used."""
    return "storage-policy-pool-" + uuid.uuid4().hex[:12]


def _create_pool(admin_client, name: str):
    """Create a storage pool, disable it, and return its identifier."""
    pool = admin_client.storage_pools.storage_pool_create(
        AdminStoragePoolCreate(
            name=name,
            description="A pool for storage policy tests.",
            storage_class="VOLUME",
        )
    )
    admin_client.storage_pools.storage_pool_update(
        pool.uuid,
        AdminStoragePoolUpdate(
            kind="uri:storage-pool-update",
            enabled=False,
        ),
    )
    return pool.uuid


def _raw_create_policy(pool_uuid, body):
    """Send a schema-invalid policy body through the raw protocol path."""
    return raw_admin_request(
        "POST",
        f"/admin/pools/storage/{pool_uuid}/policies",
        body,
    )


# ---------------------------------------------------------------------------
# Pool priority and enabled flag
# ---------------------------------------------------------------------------

def test_pool_update_changes_priority_and_enabled(admin_client):
    """A storage pool starts enabled at priority zero and can be updated."""
    pool_uuid = _create_pool(admin_client, _pool_name())

    pool = admin_client.storage_pools.storage_pool_select(pool_uuid)
    assert pool.priority == 0
    assert pool.enabled is False

    updated = admin_client.storage_pools.storage_pool_update(
        pool_uuid,
        AdminStoragePoolUpdate(
            kind="uri:storage-pool-update",
            priority=9,
            enabled=True,
        ),
    )
    assert updated.priority == 9
    assert updated.enabled is True


def test_pool_update_rejects_negative_priority(admin_client):
    """A negative storage pool priority is refused."""
    pool_uuid = _create_pool(admin_client, _pool_name())

    status, _, body = raw_admin_request(
        "POST",
        f"/admin/pools/storage/{pool_uuid}",
        {
            "kind": "uri:storage-pool-update",
            "priority": -1,
        },
    )
    assert status == 400, f"Expected 400 Bad Request, got {status}: {body}"


def test_pool_update_rejects_empty_update(admin_client):
    """A storage pool update with neither field is refused."""
    pool_uuid = _create_pool(admin_client, _pool_name())

    with pytest.raises(BadRequestException):
        admin_client.storage_pools.storage_pool_update(
            pool_uuid,
            AdminStoragePoolUpdate(
                kind="uri:storage-pool-update",
            ),
        )


# ---------------------------------------------------------------------------
# Policy CRUD
# ---------------------------------------------------------------------------

def test_policy_crud(admin_client):
    """Create, list, select, update and delete one storage policy."""
    pool_uuid = _create_pool(admin_client, _pool_name())

    created_response = admin_client.storage_policies.storage_pool_policy_create_with_http_info(
        pool_uuid,
        AdminStorageSizeFloorPolicyCreate(
            kind="size-floor",
            name="floor-128",
            minimum_size=128,
        ),
    )
    assert created_response.status_code == 201
    created = created_response.data
    assert created.uuid
    assert created.pool == pool_uuid
    assert created.kind == "size-floor"
    assert created.name == "floor-128"
    assert created.minimum_size == 128
    location = created_response.headers.get("Location", "")
    assert location.endswith(f"/admin/policies/storage/{created.uuid}")
    policy_uuid = created.uuid

    listed = admin_client.storage_policies.storage_pool_policy_list(pool_uuid)
    assert [item.uuid for item in listed] == [policy_uuid]

    selected = admin_client.storage_policies.storage_policy_select(policy_uuid)
    assert selected.name == "floor-128"

    updated = admin_client.storage_policies.storage_policy_update(
        policy_uuid,
        AdminStorageSizeFloorPolicyUpdate(
            kind="uri:storage-size-floor-policy-update",
            name="floor-128",
            minimum_size=256,
        ),
    )
    assert updated.minimum_size == 256

    admin_client.storage_policies.storage_policy_delete(policy_uuid)

    with pytest.raises(NotFoundException):
        admin_client.storage_policies.storage_policy_select(policy_uuid)


def test_policy_kind_must_use_the_schema_spelling(admin_client):
    """The generated API does not accept the old upper-case kind spelling."""
    pool_uuid = _create_pool(admin_client, _pool_name())

    status, _, body = _raw_create_policy(
        pool_uuid,
        {
            "kind": "SIZE_CEILING",
            "name": "ceiling-4",
            "maximumSize": 4,
        },
    )
    assert status == 400, f"Expected 400 Bad Request, got {status}: {body}"


def test_policy_name_in_use_is_409(admin_client):
    """A second policy with the same name in the same pool is refused."""
    pool_uuid = _create_pool(admin_client, _pool_name())
    admin_client.storage_policies.storage_pool_policy_create(
        pool_uuid,
        AdminStorageSizeFloorPolicyCreate(
            kind="size-floor",
            name="floor",
            minimum_size=8,
        ),
    )

    with pytest.raises(ConflictException):
        admin_client.storage_policies.storage_pool_policy_create(
            pool_uuid,
            AdminStorageSizeCeilingPolicyCreate(
                kind="size-ceiling",
                name="floor",
                maximum_size=4,
            ),
        )


@pytest.mark.parametrize(
    "body",
    [
        {},
        {"kind": "unknown", "name": "bad"},
        {"kind": "size-floor", "name": "floor"},
        {"kind": "size-ceiling", "name": "ceiling"},
        {"kind": "owner", "name": "owner"},
        {"kind": "time-window", "name": "window", "startHour": 9},
        {"kind": "time-window", "name": "window", "startHour": 17, "endHour": 9},
        {"kind": "size-floor", "name": "floor", "minimumSize": 0},
    ],
)
def test_invalid_policy_is_400(admin_client, body):
    """An invalid storage policy body is refused with 400."""
    pool_uuid = _create_pool(admin_client, _pool_name())

    status, _, response_body = _raw_create_policy(pool_uuid, body)
    assert status == 400, (
        f"Expected 400 Bad Request for {body}, got {status}: {response_body}"
    )


# ---------------------------------------------------------------------------
# Unknowns and malformed identifiers
# ---------------------------------------------------------------------------

def test_unknown_pool_is_404(admin_client):
    """A policy collection on an unknown pool answers 404."""
    missing = uuid.uuid4()
    with pytest.raises(NotFoundException):
        admin_client.storage_policies.storage_pool_policy_create(
            missing,
            AdminStorageSizeFloorPolicyCreate(
                kind="size-floor",
                name="floor",
                minimum_size=8,
            ),
        )


def test_malformed_pool_uuid_is_400():
    """A malformed storage pool UUID is refused with 400."""
    status, _, body = raw_admin_request(
        "GET",
        "/admin/pools/storage/not-a-uuid/policies",
    )
    assert status == 400, f"Expected 400 Bad Request, got {status}: {body}"


def test_unknown_policy_is_404(admin_client):
    """An unknown storage policy answers 404."""
    with pytest.raises(NotFoundException):
        admin_client.storage_policies.storage_policy_select(uuid.uuid4())


def test_malformed_policy_uuid_is_400():
    """A malformed storage policy UUID is refused with 400."""
    status, _, body = raw_admin_request(
        "GET",
        "/admin/policies/storage/not-a-uuid",
    )
    assert status == 400, f"Expected 400 Bad Request, got {status}: {body}"


# ---------------------------------------------------------------------------
# Authority
# ---------------------------------------------------------------------------

def test_unauthenticated_request_is_401(anonymous_admin_client):
    """The storage policy endpoints require authentication."""
    with pytest.raises(UnauthorizedException):
        anonymous_admin_client.storage_policies.storage_pool_policy_list(
            uuid.uuid4()
        )


def test_local_identity_is_403(alice_admin_client):
    """A normal identity cannot use the storage policy endpoints."""
    with pytest.raises(ForbiddenException):
        alice_admin_client.storage_policies.storage_pool_policy_list(
            uuid.uuid4()
        )
