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
#     along with this program.  If not, see <http://www.gnu.org/licenses/>.
#   </meta:licence>
# </meta:header>
#
# AIMetrics: [
#     {
#     "interval": "2026-12-02T05:03:36/2026-12-02T05:55:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.0-rc.2",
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
#       "value": 8,
#       "units": "%"
#       }
#     }
#   ]
#

"""
State-transition tests for the pool and class recorded by a storage
reservation on the docker platform.

These tests read the broker database directly (via the ``database`` fixture) to
verify the default pool stamp and the pool's live reservation view. Docker
creates a volume reservation for http(s) data and a bind reservation for file://
data, so the two classes come from the two linker paths.
"""

import base64
import json
import urllib.request
import uuid

from calycopis_conftest import (
    CALYCOPIS_URL,
    admin_credentials,
)
from calycopis_openapi_client.models import (
    IvoaComponentMetadata,
    IvoaDockerImageSpec,
    IvoaExecutionRequest,
    IvoaOfferSetResponse,
    IvoaSimpleComputeCores,
    IvoaSimpleComputeMemory,
    IvoaSimpleExecutionSessionPhase,
)
from calycopis_openapi_client.wrappers import (
    DockerContainer,
    SimpleComputeResource,
    SimpleDataResource,
)


CANTLIEI_IMAGE = "ghcr.io/zarquan/heliophorus-cantliei:sha-831ee57"
CANTLIEI_DIGEST = "sha256:6e495692cc6f1cae2023f261f433d4691aa70b19416730f8301e45fbb74bc526"


def _make_executable(name):
    """Create a DockerContainer executable (not run unless accepted)."""
    return DockerContainer(
        meta=IvoaComponentMetadata(name=f"{name}-exec"),
        image=IvoaDockerImageSpec(
            locations=[CANTLIEI_IMAGE],
            digest=CANTLIEI_DIGEST,
        ),
        command=["1", "0"],
    )


def _make_request(name, location):
    """A compute request with one data resource that auto-creates storage."""
    return IvoaExecutionRequest(
        executable=_make_executable(name),
        compute=SimpleComputeResource(
            meta=IvoaComponentMetadata(name=f"{name}-compute"),
            cores=IvoaSimpleComputeCores(min=1, max=1),
            memory=IvoaSimpleComputeMemory(min=1, max=1),
        ),
        data=[
            SimpleDataResource(
                meta=IvoaComponentMetadata(name=f"{name}-data"),
                location=location,
            ),
        ],
    )


def _submit_offer(client, name, location):
    """Submit a request and return its first OFFERED session."""
    response = client.submit_execution(
        _make_request(name, location),
        follow_redirect=True,
    )
    assert isinstance(response, IvoaOfferSetResponse), (
        f"Expected IvoaOfferSetResponse, got {type(response)}"
    )
    assert response.result == "YES", (
        f"Expected YES, got {response.result}. "
        f"Messages: {response.meta.messages if response.meta else 'none'}"
    )
    assert response.offers is not None, "Offer-set response should have offers"
    assert len(response.offers) > 0, "Offer-set response should have at least one offer"
    return response.offers[0]


def _create_storage_pool(name, storage_class):
    """Create a named storage pool with the admin credentials."""
    username, password = admin_credentials()
    credentials = base64.b64encode(
        f"{username}:{password}".encode("utf-8")
    ).decode("utf-8")
    payload = json.dumps(
        {
            "name": name,
            "description": name,
            "storageClass": storage_class,
        }
    ).encode("utf-8")
    request = urllib.request.Request(
        CALYCOPIS_URL + "/admin/pools/storage",
        data=payload,
        method="POST",
    )
    request.add_header("Accept", "application/json")
    request.add_header("Content-Type", "application/json")
    request.add_header("Authorization", f"Basic {credentials}")
    with urllib.request.urlopen(request, timeout=10) as response:
        body = json.loads(response.read().decode("utf-8"))
    return body["uuid"]


def test_http_data_records_default_volume_pool_and_class(client, database):
    """An http(s) data resource stores default-volume and VOLUME."""
    offer = _submit_offer(
        client,
        "states-storage-pool-http",
        "https://example.org/data/states-storage-pool.fits",
    )
    session_uuid = str(offer.meta.uuid)

    volume_pool = database.storage_pool_uuid("default-volume")
    assert volume_pool is not None, "The broker should seed default-volume"

    stored_pool = database.storage_reservation_pool(session_uuid)
    assert str(stored_pool) == str(volume_pool), (
        f"Storage pool [{stored_pool}] should be default-volume [{volume_pool}]"
    )
    assert database.storage_reservation_class(session_uuid) == "VOLUME", (
        "An http(s) data resource should store class VOLUME"
    )

    assert database.storage_reservation_pool_column_is_not_null(), (
        "The storage reservation pool column should be NOT NULL"
    )
    assert database.storage_reservation_pool_foreign_key_count() >= 1, (
        "The storage reservation pool column should have a foreign key"
    )
    assert database.storage_reservation_class_column_is_not_null(), (
        "The storage reservation class column should be NOT NULL"
    )


def test_file_data_records_default_bind_pool_and_class(client, database):
    """A file:// data resource stores default-bind and BIND."""
    offer = _submit_offer(
        client,
        "states-storage-pool-file",
        "file:///tmp/states-storage-pool.dat",
    )
    session_uuid = str(offer.meta.uuid)

    bind_pool = database.storage_pool_uuid("default-bind")
    assert bind_pool is not None, "The broker should seed default-bind"

    stored_pool = database.storage_reservation_pool(session_uuid)
    assert str(stored_pool) == str(bind_pool), (
        f"Storage pool [{stored_pool}] should be default-bind [{bind_pool}]"
    )
    assert database.storage_reservation_class(session_uuid) == "BIND", (
        "A file:// data resource should store class BIND"
    )


def test_storage_pool_live_view_is_scoped(client, database):
    """The live view contains an OFFERED session and drops it when rejected."""
    offer = _submit_offer(
        client,
        "states-storage-pool-live",
        "https://example.org/data/states-storage-pool-live.fits",
    )
    session_uuid = str(offer.meta.uuid)
    volume_pool = database.storage_pool_uuid("default-volume")
    other_pool = _create_storage_pool(
        "states-storage-pool-" + uuid.uuid4().hex,
        "VOLUME",
    )

    assert session_uuid in database.live_storage_reservation_sessions(volume_pool), (
        "The OFFERED storage reservation should be in default-volume's live view"
    )
    assert session_uuid not in database.live_storage_reservation_sessions(other_pool), (
        "The reservation must not appear in another storage pool's live view"
    )

    rejected = client.set_session_phase(
        session_uuid,
        IvoaSimpleExecutionSessionPhase.REJECTED,
    )
    assert rejected.phase == IvoaSimpleExecutionSessionPhase.REJECTED, (
        f"Expected REJECTED, got {rejected.phase}"
    )
    assert session_uuid not in database.live_storage_reservation_sessions(volume_pool), (
        "A rejected session must not remain in the storage pool's live view"
    )
