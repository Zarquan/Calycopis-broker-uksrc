#
# <meta:header>
#   <meta:licence>
#     Copyright (c) 2026, University of Manchester (http://www.manchester.ac.uk/)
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
#     "interval": "2026-11-16T07:05:00/2026-11-16T08:20:00",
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
#       "value": 8,
#       "units": "%"
#       }
#     }
#   ]
#

"""
Integration tests for the admin compute pool endpoints.

The admin pool API is generated from the Calycopis-adminapi schema.
These tests use the generated Python client for normal operations and raw
HTTP only for schema-invalid requests. They cover the three verbs, the
authority rules, and the input the controller refuses.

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
    AdminComputePoolCreate,
)
from calycopis_conftest import raw_admin_request


def _pool_name() -> str:
    """A pool name that no other test run has used."""
    return "pool-" + uuid.uuid4().hex[:12]


def _create_pool(admin_client, name: str, description: str = "A test pool."):
    """Create a pool as the admin and return the generated model."""
    return admin_client.compute_pools.compute_pool_create(
        AdminComputePoolCreate(
            name=name,
            description=description,
        )
    )


# ---------------------------------------------------------------------------
# Tests
# ---------------------------------------------------------------------------

def test_admin_can_create_a_pool(admin_client):
    """The admin creates a pool, and the response describes it."""
    name = _pool_name()
    response = admin_client.compute_pools.compute_pool_create_with_http_info(
        AdminComputePoolCreate(
            name=name,
            description="The pool this test created.",
        )
    )

    assert response.status_code == 201
    payload = response.data
    assert payload.name == name
    assert payload.description == "The pool this test created."
    assert payload.uuid
    assert payload.created
    assert response.headers.get("Location", "").endswith(
        f"/admin/pools/compute/{payload.uuid}"
    )


def test_created_pool_is_readable(admin_client):
    """A pool can be read back by the identifier the response gave."""
    name = _pool_name()
    created = _create_pool(admin_client, name)
    payload = admin_client.compute_pools.compute_pool_select(created.uuid)

    assert payload.uuid == created.uuid
    assert payload.name == name


def test_pool_list_contains_the_default(admin_client):
    """The pool list holds the pool the startup seed created."""
    pools = admin_client.compute_pools.compute_pool_list()
    names = [pool.name for pool in pools]
    assert "default" in names, f"The seeded default pool is missing from {names}"


def test_unauthenticated_request_is_401(anonymous_admin_client):
    """Every verb refuses a request with no credentials."""
    unknown = uuid.uuid4()
    calls = [
        lambda: anonymous_admin_client.compute_pools.compute_pool_list(),
        lambda: anonymous_admin_client.compute_pools.compute_pool_select(unknown),
        lambda: anonymous_admin_client.compute_pools.compute_pool_create(
            AdminComputePoolCreate(name=_pool_name())
        ),
    ]
    for call in calls:
        with pytest.raises(UnauthorizedException):
            call()


def test_local_identity_is_403(alice_admin_client):
    """Every verb refuses an authenticated identity that is not the admin.

    The GET verb is the regression test for the matcher order: a blanket GET
    rule placed above the admin rule would let it through.
    """
    unknown = uuid.uuid4()
    calls = [
        lambda: alice_admin_client.compute_pools.compute_pool_list(),
        lambda: alice_admin_client.compute_pools.compute_pool_select(unknown),
        lambda: alice_admin_client.compute_pools.compute_pool_create(
            AdminComputePoolCreate(name=_pool_name())
        ),
    ]
    for call in calls:
        with pytest.raises(ForbiddenException):
            call()


def test_duplicate_name_is_409(admin_client):
    """A second pool with a name already in use is refused."""
    name = _pool_name()
    _create_pool(admin_client, name)

    with pytest.raises(ConflictException):
        _create_pool(admin_client, name)


@pytest.mark.parametrize(
    "body",
    [
        {},
        {"name": ""},
        {"name": "   "},
        {"description": "No name here."},
    ],
    ids=["missing", "empty", "spaces", "only-description"],
)
def test_blank_name_is_400(body):
    """A pool without a usable name is refused."""
    status, _, response = raw_admin_request(
        "POST",
        "/admin/pools/compute",
        body,
    )

    assert status == 400, f"Expected 400 Bad Request, got {status}: {response}"


def test_unknown_uuid_is_404(admin_client):
    """A pool identifier that matches nothing is refused."""
    with pytest.raises(NotFoundException):
        admin_client.compute_pools.compute_pool_select(uuid.uuid4())


def test_malformed_uuid_is_400():
    """An identifier that is not a UUID is refused rather than becoming a 500."""
    status, _, response = raw_admin_request(
        "GET",
        "/admin/pools/compute/not-a-uuid",
    )

    assert status == 400, f"Expected 400 Bad Request, got {status}: {response}"
