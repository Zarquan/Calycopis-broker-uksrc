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
#       "value": 26,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-27T06:45:13/2026-12-27T07:14:23",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-flash",
#     "contribution": {
#       "value": 5,
#       "units": "%"
#       }
#     }
#   ]
#

"""
Atomicity tests for storage and mixed compute/storage booking.

The tests need a broker started with the testing delay enabled. They create
one-GiB volume and bind pools, disable the seeded defaults, and submit two
overlapping requests concurrently. The storage advisory lock must serialise the
two booking queries, so only one request can reserve the block.

Run with:

    SPRING_PROFILES_ACTIVE=docker ./mvnw spring-boot:run \
        -Dspring-boot.run.arguments="--calycopis.broker.testing.enabled=true --calycopis.broker.testing.delays.booking-query-to-save=3"

The tests skip if the testing delay is disabled.
"""

import json
import uuid
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timezone

import pytest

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
RACE_DELAY_SECONDS = 3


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
    if delay < RACE_DELAY_SECONDS:
        pytest.skip(
            "The storage atomicity tests need "
            "calycopis.broker.testing.enabled=true and a booking-query-to-save "
            f"delay of at least {RACE_DELAY_SECONDS} seconds."
        )
    return delay


def _create_pool(admin_client, name, storage_class):
    pool = admin_client.storage_pools.storage_pool_create(
        AdminStoragePoolCreate(
            name=name,
            description="A one-GiB storage race pool.",
            storage_class=storage_class,
        )
    )
    admin_client.create_storage_allocation(
        pool.uuid,
        AdminStorageAllocationCreate(
            size=1,
            start=datetime(1970, 1, 1, tzinfo=timezone.utc),
        ),
    )
    return pool.uuid


def _set_enabled(admin_client, pool_uuid, enabled):
    admin_client.storage_pools.storage_pool_update(
        pool_uuid,
        AdminStoragePoolUpdate(
            kind="uri:storage-pool-update",
            enabled=enabled,
        ),
    )


def _make_request(name, storage_classes):
    data = []
    if "VOLUME" in storage_classes:
        data.append(
            SimpleDataResource(
                meta=IvoaComponentMetadata(name=f"{name}-http"),
                location=f"https://example.org/data/{name}-http.fits",
            )
        )
    if "BIND" in storage_classes:
        data.append(
            SimpleDataResource(
                meta=IvoaComponentMetadata(name=f"{name}-file"),
                location=f"file:///tmp/{name}-file.dat",
            )
        )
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
        data=data,
        schedule=IvoaRequestedScheduleBlock(
            requested=IvoaRequestedScheduleItem(
                duration="PT600S",
            ),
        ),
    )


def _submit_pair(client, storage_classes, tag):
    requests = [
        _make_request(f"{tag}-{index}-{uuid.uuid4().hex[:6]}", storage_classes)
        for index in range(2)
        ]
    with ThreadPoolExecutor(max_workers=2) as pool:
        responses = list(
            pool.map(
                lambda request: client.submit_execution(
                    request,
                    follow_redirect=True,
                ),
                requests,
            )
        )
    for response in responses:
        assert isinstance(response, IvoaOfferSetResponse), (
            f"Expected IvoaOfferSetResponse, got {type(response)}"
        )
    accepted = [
        response for response in responses
        if response.result == "YES"
        ]
    assert len(accepted) == 1, (
        "Exactly one concurrent request must win the one-GiB storage block; "
        f"results were {[response.result for response in responses]}"
    )


@pytest.fixture
def race_pools(admin_client):
    volume_default = None
    bind_default = None
    volume_pool = None
    bind_pool = None
    try:
        for pool in admin_client.storage_pools.storage_pool_list():
            if pool.name == "default-volume":
                volume_default = pool.uuid
            if pool.name == "default-bind":
                bind_default = pool.uuid
        assert volume_default is not None and bind_default is not None

        volume_pool = _create_pool(
            admin_client,
            "storage-race-volume-" + uuid.uuid4().hex[:8],
            "VOLUME",
        )
        bind_pool = _create_pool(
            admin_client,
            "storage-race-bind-" + uuid.uuid4().hex[:8],
            "BIND",
        )
        _set_enabled(admin_client, volume_default, False)
        _set_enabled(admin_client, bind_default, False)
        yield {
            "volume": volume_pool,
            "bind": bind_pool,
            "volume_default": volume_default,
            "bind_default": bind_default,
        }
    finally:
        if volume_default is not None:
            _set_enabled(admin_client, volume_default, True)
        if bind_default is not None:
            _set_enabled(admin_client, bind_default, True)
        if volume_pool is not None:
            _set_enabled(admin_client, volume_pool, False)
        if bind_pool is not None:
            _set_enabled(admin_client, bind_pool, False)


def test_concurrent_volume_bookings_do_not_overcommit(client, race_delay, race_pools):
    """Two concurrent http(s) requests cannot both reserve the same GiB."""
    _submit_pair(
        client,
        {"VOLUME"},
        "storage-race-volume",
    )


def test_concurrent_bind_bookings_do_not_overcommit(client, race_delay, race_pools):
    """Two concurrent file:// requests cannot both reserve the same GiB."""
    _submit_pair(
        client,
        {"BIND"},
        "storage-race-bind",
    )


def test_concurrent_mixed_bookings_do_not_overcommit(client, race_delay, race_pools):
    """A mixed bind/volume request cannot share either one-GiB pool."""
    _submit_pair(
        client,
        {"VOLUME", "BIND"},
        "storage-race-mixed",
    )
