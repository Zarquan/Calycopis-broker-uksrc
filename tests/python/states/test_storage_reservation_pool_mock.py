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
#       "value": 5,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-23T09:52:17/2026-12-23T10:28:27",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-v4.1-flash-1017",
#     "contribution": {
#       "value": 12,
#       "units": "%"
#       }
#     }
#   ]
#

"""
State-transition tests for the pool and class recorded by a storage
reservation on the mock platform.

The mock platform is the one that accepts an explicit
IvoaSimpleStorageResource (Docker treats it as unsupported; see issue #147), so
this test covers the explicit path. It reads the broker database directly to
verify the default-volume stamp, then checks that the stored size and data
cross-reference still match the existing mock storage registration tests.
"""

from calycopis_openapi_client.models import (
    IvoaComponentMetadata,
    IvoaDockerImageSpec,
    IvoaExecutionRequest,
    IvoaOfferSetResponse,
    IvoaSimpleComputeCores,
    IvoaSimpleComputeMemory,
    IvoaSimpleStorageSize,
)
from calycopis_openapi_client.wrappers import (
    DockerContainer,
    SimpleComputeResource,
    SimpleDataResource,
    SimpleStorageResource,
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


def _make_request(name):
    """A compute request with an explicit storage and a data reference."""
    return IvoaExecutionRequest(
        executable=_make_executable(name),
        storage=[
            SimpleStorageResource(
                meta=IvoaComponentMetadata(name=f"{name}-storage"),
                size=IvoaSimpleStorageSize(min=4, max=8),
            ),
        ],
        data=[
            SimpleDataResource(
                meta=IvoaComponentMetadata(name=f"{name}-data"),
                storage=f"{name}-storage",
                location="https://example.org/data/states-mock-storage-pool.fits",
            ),
        ],
        compute=SimpleComputeResource(
            meta=IvoaComponentMetadata(name=f"{name}-compute"),
            cores=IvoaSimpleComputeCores(min=1, max=1),
            memory=IvoaSimpleComputeMemory(min=1, max=1),
        ),
    )


def test_explicit_storage_records_default_volume_pool_and_class(client, database):
    """An explicit simple storage stores default-volume and VOLUME."""
    response = client.submit_execution(
        _make_request("states-storage-pool-mock"),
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

    offer = response.offers[0]
    assert offer.storage is not None and len(offer.storage) == 1, (
        "The offer should carry the explicit storage"
    )
    storage = offer.storage[0]
    assert storage.size is not None, "The storage should carry its requested size"
    assert storage.size.min == 4, (
        f"Expected minimum size 4, got {storage.size.min}"
    )
    assert storage.size.max == 8, (
        f"Expected maximum size 8, got {storage.size.max}"
    )
    assert offer.data is not None and len(offer.data) == 1, (
        "The offer should carry the data resource"
    )
    assert str(offer.data[0].storage) == str(storage.meta.uuid), (
        "The data resource should reference the explicit storage UUID"
    )

    session_uuid = str(offer.meta.uuid)
    volume_pool = database.storage_pool_uuid("default-volume")
    assert volume_pool is not None, "The broker should seed default-volume"

    stored_pool = database.storage_reservation_pool(session_uuid)
    assert str(stored_pool) == str(volume_pool), (
        f"Storage pool [{stored_pool}] should be default-volume [{volume_pool}]"
    )
    assert database.storage_reservation_class(session_uuid) == "VOLUME", (
        "An explicit simple storage should store class VOLUME"
    )
