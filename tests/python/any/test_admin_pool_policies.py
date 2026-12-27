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
#     "interval": "2026-12-24T06:52:00/2026-12-24T07:40:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-flash",
#     "contribution": {
#       "value": 72,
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
Integration tests for the admin compute pool priority, enabled flag and policy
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
    ConflictException,
    ForbiddenException,
    NotFoundException,
    UnauthorizedException,
)
from calycopis_adminapi_client.models import (
    AdminComputeMemoryCeilingPolicyCreate,
    AdminComputeMemoryFloorPolicyCreate,
    AdminComputeMemoryFloorPolicyUpdate,
    AdminComputePoolCreate,
    AdminComputePoolUpdate,
)
from calycopis_conftest import raw_admin_request


def _pool_name() -> str:
    """A pool name that no other test run has used."""
    return "policy-pool-" + uuid.uuid4().hex[:12]


def _create_pool(admin_client, name: str):
    """Create a pool, disable it so it cannot bid in other tests, and return it."""
    pool = admin_client.compute_pools.compute_pool_create(
        AdminComputePoolCreate(
            name=name,
            description="A pool for policy tests.",
        )
    )
    admin_client.compute_pools.compute_pool_update(
        pool.uuid,
        AdminComputePoolUpdate(
            kind="uri:compute-pool-update",
            enabled=False,
        ),
    )
    return pool.uuid


def _raw_create_policy(pool_uuid, body):
    """Send a schema-invalid policy body through the raw protocol path."""
    return raw_admin_request(
        "POST",
        f"/admin/pools/compute/{pool_uuid}/policies",
        body,
    )


# ---------------------------------------------------------------------------
# Pool priority and enabled flag
# ---------------------------------------------------------------------------

def test_pool_update_changes_priority_and_enabled(admin_client):
    """A pool starts enabled at priority zero and can be updated."""
    pool_uuid = _create_pool(admin_client, _pool_name())

    pool = admin_client.compute_pools.compute_pool_select(pool_uuid)
    assert pool.priority == 0
    assert pool.enabled is False

    updated = admin_client.compute_pools.compute_pool_update(
        pool_uuid,
        AdminComputePoolUpdate(
            kind="uri:compute-pool-update",
            priority=9,
            enabled=True,
        ),
    )
    assert updated.priority == 9
    assert updated.enabled is True


def test_pool_update_rejects_negative_priority(admin_client):
    """A negative priority is refused."""
    pool_uuid = _create_pool(admin_client, _pool_name())

    status, _, body = raw_admin_request(
        "POST",
        f"/admin/pools/compute/{pool_uuid}",
        {
            "kind": "uri:compute-pool-update",
            "priority": -1,
        },
    )
    assert status == 400, f"Expected 400 Bad Request, got {status}: {body}"


# ---------------------------------------------------------------------------
# Policy CRUD
# ---------------------------------------------------------------------------

def test_policy_crud(admin_client):
    """Create, list, select, update and delete one policy."""
    pool_uuid = _create_pool(admin_client, _pool_name())

    created_response = admin_client.compute_policies.compute_pool_policy_create_with_http_info(
        pool_uuid,
        AdminComputeMemoryFloorPolicyCreate(
            kind="memory-floor",
            name="floor-128",
            minimum_memory=128,
        ),
    )
    assert created_response.status_code == 201
    created = created_response.data
    assert created.uuid
    assert created.pool == pool_uuid
    assert created.kind == "memory-floor"
    assert created.name == "floor-128"
    assert created.minimum_memory == 128
    location = created_response.headers.get("Location", "")
    assert location.endswith(f"/admin/policies/compute/{created.uuid}")
    policy_uuid = created.uuid

    listed = admin_client.compute_policies.compute_pool_policy_list(pool_uuid)
    assert [item.uuid for item in listed] == [policy_uuid]

    selected = admin_client.compute_policies.compute_policy_select(policy_uuid)
    assert selected.name == "floor-128"

    updated = admin_client.compute_policies.compute_policy_update(
        policy_uuid,
        AdminComputeMemoryFloorPolicyUpdate(
            kind="uri:compute-memory-floor-policy-update",
            name="floor-128",
            minimum_memory=256,
        ),
    )
    assert updated.minimum_memory == 256

    admin_client.compute_policies.compute_policy_delete(policy_uuid)

    with pytest.raises(NotFoundException):
        admin_client.compute_policies.compute_policy_select(policy_uuid)


def test_policy_kind_must_use_the_schema_spelling(admin_client):
    """The generated API does not accept the old upper-case kind spelling."""
    pool_uuid = _create_pool(admin_client, _pool_name())

    status, _, body = _raw_create_policy(
        pool_uuid,
        {
            "kind": "MEMORY_CEILING",
            "name": "ceiling-64",
            "maximumMemory": 64,
        },
    )
    assert status == 400, f"Expected 400 Bad Request, got {status}: {body}"


def test_policy_name_in_use_is_409(admin_client):
    """Two policies in one pool cannot share a name."""
    pool_uuid = _create_pool(admin_client, _pool_name())
    admin_client.compute_policies.compute_pool_policy_create(
        pool_uuid,
        AdminComputeMemoryFloorPolicyCreate(
            kind="memory-floor",
            name="floor",
            minimum_memory=64,
        ),
    )

    with pytest.raises(ConflictException):
        admin_client.compute_policies.compute_pool_policy_create(
            pool_uuid,
            AdminComputeMemoryCeilingPolicyCreate(
                kind="memory-ceiling",
                name="floor",
                maximum_memory=128,
            ),
        )


@pytest.mark.parametrize(
    "body",
    [
        {"kind": "memory-floor", "name": "missing-floor"},
        {"kind": "memory-floor", "name": "negative-floor", "minimumMemory": -1},
        {"kind": "memory-floor", "name": "wrong-field", "maximumMemory": 64},
        {"kind": "time-window", "name": "overnight", "startHour": 17, "endHour": 9},
        {"kind": "not-a-kind", "name": "unknown"},
    ],
)
def test_invalid_policy_is_400(admin_client, body):
    """A policy that does not fit its kind is refused."""
    pool_uuid = _create_pool(admin_client, _pool_name())

    status, _, response = _raw_create_policy(pool_uuid, body)
    assert status == 400, f"Expected 400 Bad Request, got {status}: {response}"


def test_unknown_pool_is_404(admin_client):
    """Listing policies under an unknown pool is 404."""
    with pytest.raises(NotFoundException):
        admin_client.compute_policies.compute_pool_policy_list(uuid.uuid4())


def test_malformed_pool_uuid_is_400():
    """A malformed pool identifier is refused."""
    status, _, body = raw_admin_request(
        "GET",
        "/admin/pools/compute/not-a-uuid/policies",
    )
    assert status == 400, f"Expected 400 Bad Request, got {status}: {body}"


def test_unknown_policy_is_404(admin_client):
    """Selecting an unknown policy is 404."""
    with pytest.raises(NotFoundException):
        admin_client.compute_policies.compute_policy_select(uuid.uuid4())


def test_unauthenticated_request_is_401(anonymous_admin_client):
    """The policy endpoints are closed to anonymous callers."""
    with pytest.raises(UnauthorizedException):
        anonymous_admin_client.compute_policies.compute_pool_policy_list(uuid.uuid4())


def test_local_identity_is_403(alice_admin_client):
    """A local identity is authenticated but not an admin."""
    with pytest.raises(ForbiddenException):
        alice_admin_client.compute_policies.compute_policy_select(uuid.uuid4())
