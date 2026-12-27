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
#     "timestamp": "2026-11-28T03:00:00",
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
#       "value": 7,
#       "units": "%"
#       }
#     }
#   ]
#

"""
Integration tests for the admin storage pool endpoints.

The admin pool API is generated from the Calycopis-adminapi schema.
These tests use the generated Python client for normal operations and raw
HTTP only for schema-invalid requests. They cover the three verbs, the
authority rules, the storage class rules and the input the controller refuses.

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
    AdminStoragePoolCreate,
)
from calycopis_conftest import raw_admin_request


def _pool_name() -> str:
    """A pool name that no other test run has used."""
    return "storage-" + uuid.uuid4().hex[:12]


def _create_pool(
    admin_client,
    name: str,
    storage_class=None,
    description: str = "A test storage pool.",
):
    """Create a storage pool as the admin and return the generated model."""
    request = AdminStoragePoolCreate(
        name=name,
        description=description,
    )
    if storage_class is not None:
        request = AdminStoragePoolCreate(
            name=name,
            description=description,
            storage_class=storage_class,
        )
    return admin_client.storage_pools.storage_pool_create(request)


# ---------------------------------------------------------------------------
# Tests
# ---------------------------------------------------------------------------

def test_admin_can_create_a_bind_pool(admin_client):
    """The admin creates a bind pool, and the response describes it."""
    name = _pool_name()
    response = admin_client.storage_pools.storage_pool_create_with_http_info(
        AdminStoragePoolCreate(
            name=name,
            description="A test storage pool.",
            storage_class="BIND",
        )
    )

    assert response.status_code == 201
    payload = response.data
    assert payload.name == name
    assert payload.description == "A test storage pool."
    assert payload.storage_class == "BIND"
    assert payload.priority == 0
    assert payload.enabled is True
    assert payload.uuid
    assert payload.created
    assert response.headers.get("Location", "").endswith(
        f"/admin/pools/storage/{payload.uuid}"
    )


def test_create_without_a_class_defaults_to_volume(admin_client):
    """A pool created without a class serves VOLUME."""
    name = _pool_name()
    created = _create_pool(admin_client, name)

    assert created.storage_class == "VOLUME"


def test_create_rejects_a_lower_case_class():
    """A storage class must use the schema spelling."""
    status, _, body = raw_admin_request(
        "POST",
        "/admin/pools/storage",
        {
            "name": _pool_name(),
            "storageClass": "bind",
        },
    )
    assert status == 400, f"Expected 400 Bad Request, got {status}: {body}"


def test_create_rejects_a_blank_class():
    """A blank storage class is not the same as an omitted class."""
    status, _, body = raw_admin_request(
        "POST",
        "/admin/pools/storage",
        {
            "name": _pool_name(),
            "storageClass": "   ",
        },
    )
    assert status == 400, f"Expected 400 Bad Request, got {status}: {body}"


def test_created_pool_is_readable(admin_client):
    """A pool can be read back by the identifier the response gave."""
    name = _pool_name()
    created = _create_pool(admin_client, name, "VOLUME")

    payload = admin_client.storage_pools.storage_pool_select(created.uuid)
    assert payload.uuid == created.uuid
    assert payload.name == name
    assert payload.storage_class == "VOLUME"


def test_pool_list_contains_both_defaults(admin_client):
    """The list holds both storage pools the startup seed created."""
    pools = admin_client.storage_pools.storage_pool_list()
    by_name = {pool.name: pool for pool in pools}
    assert "default-volume" in by_name, f"The seeded volume pool is missing from {list(by_name)}"
    assert "default-bind" in by_name, f"The seeded bind pool is missing from {list(by_name)}"
    assert by_name["default-volume"].storage_class == "VOLUME"
    assert by_name["default-bind"].storage_class == "BIND"


def test_unauthenticated_request_is_401(anonymous_admin_client):
    """Every verb refuses a request with no credentials."""
    unknown = uuid.uuid4()
    calls = [
        lambda: anonymous_admin_client.storage_pools.storage_pool_list(),
        lambda: anonymous_admin_client.storage_pools.storage_pool_select(unknown),
        lambda: anonymous_admin_client.storage_pools.storage_pool_create(
            AdminStoragePoolCreate(name=_pool_name())
        ),
    ]
    for call in calls:
        with pytest.raises(UnauthorizedException):
            call()


def test_local_identity_is_403(alice_admin_client):
    """Every verb refuses an authenticated identity that is not the admin."""
    unknown = uuid.uuid4()
    calls = [
        lambda: alice_admin_client.storage_pools.storage_pool_list(),
        lambda: alice_admin_client.storage_pools.storage_pool_select(unknown),
        lambda: alice_admin_client.storage_pools.storage_pool_create(
            AdminStoragePoolCreate(name=_pool_name())
        ),
    ]
    for call in calls:
        with pytest.raises(ForbiddenException):
            call()


def test_duplicate_name_is_409(admin_client):
    """A second pool with a name already in use is refused, across classes."""
    name = _pool_name()
    _create_pool(admin_client, name, "VOLUME")

    with pytest.raises(ConflictException):
        _create_pool(admin_client, name, "BIND")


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
        "/admin/pools/storage",
        body,
    )

    assert status == 400, f"Expected 400 Bad Request, got {status}: {response}"


@pytest.mark.parametrize(
    "storage_class",
    ["TAPE", "volume-ish"],
    ids=["unknown", "unknown-with-hyphen"],
)
def test_invalid_class_is_400(storage_class):
    """A class that is not VOLUME or BIND is refused."""
    status, _, response = raw_admin_request(
        "POST",
        "/admin/pools/storage",
        {
            "name": _pool_name(),
            "storageClass": storage_class,
        },
    )

    assert status == 400, f"Expected 400 Bad Request, got {status}: {response}"


def test_unknown_uuid_is_404(admin_client):
    """A pool identifier that matches nothing is refused."""
    with pytest.raises(NotFoundException):
        admin_client.storage_pools.storage_pool_select(uuid.uuid4())


def test_malformed_uuid_is_400():
    """An identifier that is not a UUID is refused rather than becoming a 500."""
    status, _, response = raw_admin_request(
        "GET",
        "/admin/pools/storage/not-a-uuid",
    )

    assert status == 400, f"Expected 400 Bad Request, got {status}: {response}"
