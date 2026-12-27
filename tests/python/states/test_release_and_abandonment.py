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
#     "interval": "2026-12-10T11:38:00/2026-12-10T13:00:00",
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
#       "value": 9,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-24T06:52:00/2026-12-24T07:40:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-flash",
#     "contribution": {
#       "value": 7,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-27T06:45:13/2026-12-27T07:14:23",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-flash",
#     "contribution": {
#       "value": 2,
#       "units": "%"
#       }
#     }
#   ]
#

"""
State-transition tests for rejection, sibling release and abandonment.

The tests read the broker database directly to check that rejected or expired
sessions no longer hold live reservations and that their component release
requests are consumed.
"""

import time
import uuid
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timezone

import pytest

from calycopis_adminapi_client.models import AdminStoragePoolUpdate
from calycopis_openapi_client.exceptions import BadRequestException
from calycopis_openapi_client.models import (
    IvoaComponentMetadata,
    IvoaDockerImageSpec,
    IvoaExecutionRequest,
    IvoaOfferSetResponse,
    IvoaRequestedScheduleBlock,
    IvoaRequestedScheduleItem,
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

RELEASE_TIMEOUT_SECONDS = 90
POLL_INTERVAL_SECONDS = 2


def _make_request(name, file_data=False):
    """A request with compute and one data resource."""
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
                meta=IvoaComponentMetadata(name=f"{name}-data"),
                location=(
                    f"file:///tmp/{name}-data.dat"
                    if file_data
                    else f"https://example.org/data/{name}-data.fits"
                ),
            ),
        ],
        schedule=IvoaRequestedScheduleBlock(
            requested=IvoaRequestedScheduleItem(
                duration="PT600S",
            ),
        ),
    )


def _submit(client, name, file_data=False):
    response = client.submit_execution(
        _make_request(name, file_data=file_data),
        follow_redirect=True,
    )
    assert isinstance(response, IvoaOfferSetResponse), (
        f"Expected IvoaOfferSetResponse, got {type(response)}"
    )
    return response


def _wait_for_release_requests(database, session_uuid):
    deadline = time.monotonic() + RELEASE_TIMEOUT_SECONDS
    last = None
    while time.monotonic() < deadline:
        last = database.release_request_count(session_uuid)
        if last == 0:
            return
        time.sleep(POLL_INTERVAL_SECONDS)
    raise AssertionError(
        f"Release requests for session [{session_uuid}] did not drain, "
        f"last count [{last}]"
    )


def test_accept_rejects_and_releases_siblings(client, database):
    """Accepting one offer rejects its siblings and releases their components."""
    response = _submit(
        client,
        "states-release-accept-" + uuid.uuid4().hex[:8],
        file_data=True,
    )
    assert response.result == "YES", (
        f"Expected YES, got {response.result}. "
        f"Messages: {response.meta.messages if response.meta else 'none'}"
    )
    assert response.offers is not None and len(response.offers) > 1, (
        "The test needs more than one offer to exercise sibling rejection"
    )

    accepted = response.offers[0]
    siblings = response.offers[1:]
    accepted_session = client.set_session_phase(
        accepted.meta.uuid,
        IvoaSimpleExecutionSessionPhase.ACCEPTED,
    )
    assert accepted_session.phase == IvoaSimpleExecutionSessionPhase.ACCEPTED

    for sibling in siblings:
        deadline = time.monotonic() + RELEASE_TIMEOUT_SECONDS
        last = None
        while time.monotonic() < deadline:
            last = client.get_session(sibling.meta.uuid)
            if last.phase == IvoaSimpleExecutionSessionPhase.REJECTED:
                break
            time.sleep(POLL_INTERVAL_SECONDS)
        assert last.phase == IvoaSimpleExecutionSessionPhase.REJECTED, (
            f"Sibling [{sibling.meta.uuid}] remained [{last.phase}]"
        )
        assert database.session_phase(sibling.meta.uuid) == "REJECTED"
        _wait_for_release_requests(database, sibling.meta.uuid)

    volume_pool = database.storage_pool_uuid("default-volume")
    live = database.live_storage_reservation_sessions(volume_pool)
    for sibling in siblings:
        assert str(sibling.meta.uuid) not in live, (
            f"Rejected sibling [{sibling.meta.uuid}] still has a live storage reservation"
        )


def test_accept_refresh_sees_external_phase_change(client, database):
    """Accept must observe a session phase changed outside the broker."""
    response = _submit(
        client,
        "states-review-refresh-" + uuid.uuid4().hex[:8],
    )
    assert response.result == "YES"
    offer = response.offers[0]
    session_uuid = str(offer.meta.uuid)

    database.set_session_phase(
        session_uuid,
        "REJECTED",
    )

    with pytest.raises(BadRequestException) as error:
        client.set_session_phase(
            session_uuid,
            IvoaSimpleExecutionSessionPhase.ACCEPTED,
        )
    assert "Invalid phase transition" in str(error.value)
    assert database.session_phase(session_uuid) == "REJECTED"


def test_concurrent_accepts_only_one_succeeds(client, database):
    """Two accepts for the same offer set cannot both succeed."""
    response = _submit(
        client,
        "states-release-concurrent-" + uuid.uuid4().hex[:8],
        file_data=True,
    )
    assert response.result == "YES"
    assert response.offers is not None and len(response.offers) > 1

    offers = response.offers[:2]

    def accept(offer):
        try:
            session = client.set_session_phase(
                offer.meta.uuid,
                IvoaSimpleExecutionSessionPhase.ACCEPTED,
            )
            return offer.meta.uuid, session, None
        except Exception as error:
            return offer.meta.uuid, None, error

    with ThreadPoolExecutor(max_workers=2) as pool:
        results = list(
            pool.map(accept, offers)
            )

    successes = [
        result for result in results
        if result[2] is None
        ]
    assert len(successes) == 1, (
        f"Expected exactly one accepted offer, got {successes}"
    )

    accepted_uuid = successes[0][0]
    for offer in response.offers:
        if offer.meta.uuid == accepted_uuid:
            continue
        deadline = time.monotonic() + RELEASE_TIMEOUT_SECONDS
        last = None
        while time.monotonic() < deadline:
            last = client.get_session(offer.meta.uuid)
            if last.phase == IvoaSimpleExecutionSessionPhase.REJECTED:
                break
            time.sleep(POLL_INTERVAL_SECONDS)
        assert last.phase == IvoaSimpleExecutionSessionPhase.REJECTED, (
            f"Sibling [{offer.meta.uuid}] remained [{last.phase}]"
        )
        _wait_for_release_requests(database, offer.meta.uuid)


def test_storage_failure_rejects_and_releases(client, database, admin_client):
    """A failed storage candidate is rejected and its components are released."""
    bind_pool = database.storage_pool_uuid("default-bind")
    assert bind_pool is not None

    admin_client.storage_pools.storage_pool_update(
        bind_pool,
        AdminStoragePoolUpdate(
            kind="uri:storage-pool-update",
            enabled=False,
        ),
    )
    try:
        request = _make_request(
            "states-release-failure-" + uuid.uuid4().hex[:8]
            )
        request.data.append(
            SimpleDataResource(
                meta=IvoaComponentMetadata(name="states-release-failure-file"),
                location="file:///tmp/states-release-failure.dat",
            )
        )
        response = client.submit_execution(
            request,
            follow_redirect=True,
        )
        assert response.result == "NO", (
            f"Expected NO, got {response.result}. "
            f"Messages: {response.meta.messages if response.meta else 'none'}"
        )
        sessions = database.sessions_for_offerset(str(response.meta.uuid))
        assert sessions, "The rejected candidate session should still be recorded"
        for session_uuid, phase in sessions:
            assert phase == "REJECTED", (
                f"Expected REJECTED, got [{phase}] for [{session_uuid}]"
            )
            _wait_for_release_requests(database, str(session_uuid))
            component_phases = database.session_component_phases(
                str(session_uuid)
                )
            assert component_phases, (
                f"Session [{session_uuid}] should have lifecycle components"
            )
            live_phases = {
                "WAITING",
                "PREPARING",
                "AVAILABLE",
                "RUNNING",
                "RELEASING",
            }
            assert all(
                component_phase not in live_phases
                for component_phase in component_phases
            ), (
                f"Rejected session [{session_uuid}] still has live component "
                f"phases {component_phases}"
            )
    finally:
        admin_client.storage_pools.storage_pool_update(
            bind_pool,
            AdminStoragePoolUpdate(
                kind="uri:storage-pool-update",
                enabled=True,
            ),
        )


def test_abandoned_storage_offer_expires(client, database):
    """An unaccepted storage offer expires without a live reservation."""
    response = _submit(client, "states-release-expiry-" + uuid.uuid4().hex[:8])
    assert response.result == "YES"
    offer = response.offers[0]
    expires = offer.expires
    if expires.tzinfo is None:
        expires = expires.replace(tzinfo=timezone.utc)
    remaining = (expires - datetime.now(timezone.utc)).total_seconds()
    if remaining > 60:
        pytest.skip(
            "The broker expiry timeout is longer than this test's window. "
            f"Session expires in {remaining:.0f} seconds. Start the broker "
            "with a short EXPIRED timeout to run this test."
        )

    deadline = time.monotonic() + remaining + 30
    last = None
    while time.monotonic() < deadline:
        last = client.get_session(offer.meta.uuid)
        if last.phase == IvoaSimpleExecutionSessionPhase.EXPIRED:
            break
        time.sleep(POLL_INTERVAL_SECONDS)
    assert last.phase == IvoaSimpleExecutionSessionPhase.EXPIRED, (
        f"Expected EXPIRED, got [{last.phase}]"
    )
    assert database.session_phase(offer.meta.uuid) == "EXPIRED"
    _wait_for_release_requests(database, offer.meta.uuid)

    volume_pool = database.storage_pool_uuid("default-volume")
    assert str(offer.meta.uuid) not in database.live_storage_reservation_sessions(volume_pool)
