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
#     "interval": "2026-12-09T18:00:00/2026-12-09T20:00:00",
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
#       "value": 8,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-24T06:52:00/2026-12-24T07:40:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-flash",
#     "contribution": {
#       "value": 37,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-27T06:45:13/2026-12-27T07:14:23",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-flash",
#     "contribution": {
#       "value": 6,
#       "units": "%"
#       }
#     }
#   ]
#

"""
Race tests between storage booking and allocation deletion.

Both paths take the storage resource-type booking lock. A delete that wins the
lock before a booking removes the capacity, so the booking must see no space.
A delete that waits for a booking must refuse with 409 when the reservation is
live.
"""

import json
import time
import urllib.request
import uuid
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timezone

import pytest

from calycopis_adminapi_client.exceptions import ApiException as AdminApiException
from calycopis_adminapi_client.models import (
    AdminStorageAllocationCreate,
    AdminStoragePoolCreate,
    AdminStoragePoolUpdate,
)
from calycopis_conftest import CALYCOPIS_URL
from calycopis_openapi_client.models import (
    IvoaComponentMetadata,
    IvoaDockerImageSpec,
    IvoaExecutionRequest,
    IvoaOfferSetResponse,
    IvoaRequestedScheduleBlock,
    IvoaRequestedScheduleItem,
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


def _testing_delay():
    with urllib.request.urlopen(
        f"{CALYCOPIS_URL}/actuator/info",
        timeout=30,
    ) as response:
        info = json.load(response)
    testing = info.get("testing") or {}
    if not testing.get("enabled"):
        return 0
    return testing.get("booking-query-to-save-delay-seconds") or 0


@pytest.fixture(scope="module")
def race_delay():
    delay = _testing_delay()
    if delay < 3:
        pytest.skip(
            "The allocation-booking race tests need "
            "calycopis.broker.testing.enabled=true and a booking-query-to-save "
            "delay of at least 3 seconds."
        )
    return delay


def _make_request(name):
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
        ],
        schedule=IvoaRequestedScheduleBlock(
            requested=IvoaRequestedScheduleItem(
                duration="PT600S",
            ),
        ),
    )


def _create_pool_and_allocation(admin_client):
    pool = admin_client.storage_pools.storage_pool_create(
        AdminStoragePoolCreate(
            name="storage-race-alloc-" + uuid.uuid4().hex[:8],
            description="A one-GiB allocation race pool.",
            storage_class="VOLUME",
        )
    )
    allocation = admin_client.create_storage_allocation(
        pool.uuid,
        AdminStorageAllocationCreate(
            size=1,
            start=datetime(1970, 1, 1, tzinfo=timezone.utc),
        ),
    )
    return pool.uuid, allocation.uuid


def _set_enabled(admin_client, pool_uuid, enabled):
    admin_client.storage_pools.storage_pool_update(
        pool_uuid,
        AdminStoragePoolUpdate(
            kind="uri:storage-pool-update",
            enabled=enabled,
        ),
    )


def _delete_status(admin_client, identifier):
    """Delete a storage allocation and return its HTTP status."""
    try:
        admin_client.storage_allocations.storage_allocation_delete(identifier)
        return 204
    except AdminApiException as error:
        return error.status


def _submit(client, name):
    response = client.submit_execution(
        _make_request(name),
        follow_redirect=True,
    )
    assert isinstance(response, IvoaOfferSetResponse), (
        f"Expected IvoaOfferSetResponse, got {type(response)}"
    )
    return response


@pytest.fixture
def race_allocation(admin_client):
    default_volume = None
    for pool in admin_client.storage_pools.storage_pool_list():
        if pool.name == "default-volume":
            default_volume = pool.uuid
    assert default_volume is not None

    pool, allocation = _create_pool_and_allocation(admin_client)
    _set_enabled(admin_client, default_volume, False)
    try:
        yield {
            "pool": pool,
            "allocation": allocation,
            "default": default_volume,
        }
    finally:
        _set_enabled(admin_client, default_volume, True)
        _set_enabled(admin_client, pool, False)


def test_delete_before_booking_leaves_no_stale_capacity(
    client,
    admin_client,
    race_delay,
    race_allocation,
):
    """A delete racing a booking cannot leave both a live reservation and no capacity."""
    with ThreadPoolExecutor(max_workers=2) as pool:
        booking_future = pool.submit(
            _submit,
            client,
            "states-alloc-race-immediate-" + uuid.uuid4().hex[:8],
        )
        delete_future = pool.submit(
            _delete_status,
            admin_client,
            race_allocation["allocation"],
        )
        response = booking_future.result()
        status = delete_future.result()

    assert status in (204, 409), f"Unexpected delete status {status}"
    if response.result == "YES":
        assert status == 409, (
            "A live booking must prevent the allocation delete"
        )
    else:
        assert status == 204, (
            "A delete that removed the capacity before the booking should succeed"
        )


def test_delete_after_booking_is_refused(
    client,
    admin_client,
    race_delay,
    race_allocation,
):
    """A delete that waits for a live booking must fail with 409."""
    response = _submit(
        client,
        "states-alloc-race-late-" + uuid.uuid4().hex[:8],
    )
    time.sleep(race_delay + 1)
    status = _delete_status(
        admin_client,
        race_allocation["allocation"],
    )
    assert response.result == "YES", (
        f"Expected a booking, got {response.result}. "
        f"Messages: {response.meta.messages if response.meta else 'none'}"
    )
    assert status == 409, (
        f"A live booking must refuse the delete, got {status}"
    )
