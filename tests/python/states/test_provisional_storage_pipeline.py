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
#     "interval": "2026-12-09T06:45:00/2026-12-09T07:35:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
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
#       "value": 6,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-24T06:52:00/2026-12-24T07:40:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-flash",
#     "contribution": {
#       "value": 25,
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

"""
State-transition tests for the provisional compute-and-storage pipeline.

The docker platform auto-creates a volume reservation for http(s) data and a
bind reservation for file:// data. These tests read the broker database directly
to check that both reservations carry the expected pool, class, size and window,
and that a candidate is rejected when one of its storage classes has no enabled
pool.
"""

import uuid

from calycopis_adminapi_client.models import (
    AdminStoragePoolCreate,
    AdminStoragePoolUpdate,
)
from calycopis_openapi_client.models import (
    IvoaComponentMetadata,
    IvoaDockerImageSpec,
    IvoaExecutionRequest,
    IvoaOfferSetResponse,
    IvoaSimpleComputeCores,
    IvoaSimpleComputeMemory,
)
from calycopis_openapi_client.wrappers import (
    DockerContainer,
    SimpleComputeResource,
    SimpleDataResource,
)


CANTLIEI_IMAGE = "ghcr.io/zarquan/heliophorus-cantliei:sha-831ee57"
CANTLIEI_DIGEST = "sha256:6e495692cc6f1cae2023f261f433d4691aa70b19416730f8301e45fbb74bc526"


def _make_request(name):
    """A compute request with one http(s) and one file:// data resource."""
    return IvoaExecutionRequest(
        executable=DockerContainer(
            meta=IvoaComponentMetadata(name=f"{name}-exec"),
            image=IvoaDockerImageSpec(
                locations=[CANTLIEI_IMAGE],
                digest=CANTLIEI_DIGEST,
            ),
            command=["1", "0"],
        ),
        compute=SimpleComputeResource(
            meta=IvoaComponentMetadata(name=f"{name}-compute"),
            cores=IvoaSimpleComputeCores(min=1, max=1),
            memory=IvoaSimpleComputeMemory(min=1, max=1),
        ),
        data=[
            SimpleDataResource(
                meta=IvoaComponentMetadata(name=f"{name}-http"),
                location=f"https://example.org/data/{name}-http.fits",
            ),
            SimpleDataResource(
                meta=IvoaComponentMetadata(name=f"{name}-file"),
                location=f"file:///tmp/{name}-file.dat",
            ),
        ],
    )


def _submit(client, name):
    """Submit a request and return its first offered session."""
    response = client.submit_execution(
        _make_request(name),
        follow_redirect=True,
    )
    assert isinstance(response, IvoaOfferSetResponse), (
        f"Expected IvoaOfferSetResponse, got {type(response)}"
    )
    assert response.result == "YES", (
        f"Expected YES, got {response.result}. "
        f"Messages: {response.meta.messages if response.meta else 'none'}"
    )
    assert response.offers is not None and len(response.offers) > 0
    return response.offers[0]


def _set_storage_pool_enabled(admin_client, pool_uuid, enabled):
    """Change a storage pool's enabled flag through the generated client."""
    admin_client.storage_pools.storage_pool_update(
        pool_uuid,
        AdminStoragePoolUpdate(
            kind="uri:storage-pool-update",
            enabled=enabled,
        ),
    )


def test_http_and_file_data_book_volume_and_bind(client, database):
    """A request with both data classes gets two reservations in the right pools."""
    offer = _submit(client, "states-provisional-" + uuid.uuid4().hex[:8])
    session_uuid = str(offer.meta.uuid)

    rows = database.storage_reservations(session_uuid)
    assert len(rows) == 2, f"Expected two storage reservations, got {rows}"
    by_class = {row[1]: row for row in rows}
    assert set(by_class) == {"VOLUME", "BIND"}, (
        f"Expected VOLUME and BIND reservations, got {by_class}"
    )

    volume = by_class["VOLUME"]
    bind = by_class["BIND"]
    assert str(volume[0]) == str(database.storage_pool_uuid("default-volume"))
    assert str(bind[0]) == str(database.storage_pool_uuid("default-bind"))
    assert volume[2] == 1 and volume[3] == 1
    assert bind[2] == 1 and bind[3] == 1

    compute = database.compute_reservation_schedule(session_uuid)
    assert compute is not None, "The candidate should have a compute reservation"
    for row in rows:
        assert row[6] <= compute[0], (
            "Storage preparation must start before the compute candidate prepares"
        )
        assert row[8] <= compute[0], (
            "Storage must be available before the compute candidate prepares"
        )
        assert row[11] >= compute[4] + compute[5], (
            "Storage must be held through compute release"
        )


def test_direct_execution_with_data_books_storage(client, database):
    """The direct path runs the same pipeline and books both data classes."""
    session = client.direct_execute(
        _make_request("states-provisional-direct")
    )
    session_uuid = str(session.meta.uuid)
    rows = database.storage_reservations(session_uuid)
    assert len(rows) == 2, f"Expected two storage reservations, got {rows}"
    classes = {row[1] for row in rows}
    assert classes == {"VOLUME", "BIND"}, (
        f"Expected VOLUME and BIND reservations, got {classes}"
    )
def test_volume_pool_without_capacity_is_rejected(
    client,
    database,
    admin_client,
):
    """An enabled pool with no allocations cannot book and the candidate drops."""
    volume_pool = database.storage_pool_uuid("default-volume")
    assert volume_pool is not None

    empty_pool = admin_client.storage_pools.storage_pool_create(
        AdminStoragePoolCreate(
            name="states-capacity-" + uuid.uuid4().hex[:8],
            description="A storage pool without an allocation.",
            storage_class="VOLUME",
        )
    )
    _set_storage_pool_enabled(admin_client, volume_pool, False)
    try:
        response = client.submit_execution(
            _make_request("states-provisional-capacity"),
            follow_redirect=True,
        )
        assert response.result == "NO", (
            f"Expected NO, got {response.result}. "
            f"Messages: {response.meta.messages if response.meta else 'none'}"
        )
        messages = response.meta.messages if response.meta else []
        types = [message.kind for message in messages]
        assert "urn:storage-capacity-unavailable" in types, (
            f"Expected a capacity reason, got {types}"
        )
        assert not response.offers, (
            "A rejected candidate must not appear in the offers"
        )
    finally:
        _set_storage_pool_enabled(admin_client, volume_pool, True)
        _set_storage_pool_enabled(admin_client, empty_pool.uuid, False)


def test_missing_bind_pool_rejects_candidate_and_leaves_no_live_storage(
    client,
    database,
    admin_client,
):
    """A partial storage booking rejects the candidate and releases its rows."""
    bind_pool = database.storage_pool_uuid("default-bind")
    volume_pool = database.storage_pool_uuid("default-volume")
    assert bind_pool is not None and volume_pool is not None

    _set_storage_pool_enabled(admin_client, bind_pool, False)
    try:
        response = client.submit_execution(
            _make_request("states-provisional-missing-bind"),
            follow_redirect=True,
        )
        assert response.result == "NO", (
            f"Expected NO, got {response.result}. "
            f"Messages: {response.meta.messages if response.meta else 'none'}"
        )
        messages = response.meta.messages if response.meta else []
        types = [message.kind for message in messages]
        assert "urn:no-enabled-storage-pool" in types, (
            f"Expected a missing-pool reason, got {types}"
        )
        assert not response.offers, (
            "A rejected candidate must not appear in the offers"
        )
        sessions = database.sessions_for_offerset(str(response.meta.uuid))
        assert sessions, "The rejected candidate session should still be recorded"
        live = database.live_storage_reservation_sessions(volume_pool)
        for session_uuid, phase in sessions:
            assert str(session_uuid) not in live, (
                f"Rejected candidate [{session_uuid}] phase [{phase}] "
                "must not have a live storage reservation"
            )
    finally:
        _set_storage_pool_enabled(admin_client, bind_pool, True)
