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
#     "timestamp": "2026-04-11T06:00:00",
#     "name": "Cursor CLI",
#     "version": "2026.02.13-41ac335",
#     "model": "Claude 4.6 Opus (Thinking)",
#     "contribution": {
#       "value": 100,
#       "units": "%"
#       }
#     },
#     {
#     "timestamp": "2026-06-02T13:37:00",
#     "name": "Cursor CLI",
#     "version": "2026.02.13-41ac335",
#     "model": "Claude 4.6 Opus (Thinking)",
#     "contribution": {
#       "value": 5,
#       "units": "%"
#       }
#     },
#     {
#     "timestamp": "2026-09-14T11:11:41",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.1.1-rc.2",
#     "model": "deepseek-v4-flash",
#     "contribution": {
#       "value": 10,
#       "units": "%"
#       }
#     },
#     {
#     "timestamp": "2026-11-19T17:47:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.0-rc.2",
#     "model": "deepseek-v4.1-flash-1017",
#     "contribution": {
#       "value": 25,
#       "units": "%"
#       }
#     },
#     {
#     "timestamp": "2026-11-19T18:40:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.0-rc.2",
#     "model": "deepseek-v4.1-flash-1017",
#     "contribution": {
#       "value": 5,
#       "units": "%"
#       }
#     },
#     {
#     "timestamp": "2026-11-20T13:45:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.0-rc.2",
#     "model": "deepseek-v4.1-flash-1017",
#     "contribution": {
#       "value": 5,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-11-27T18:30:00/2026-11-27T18:41:01",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.0-rc.2",
#     "model": "deepseek-v4.1-flash-1017",
#     "contribution": {
#       "value": 2,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-23T09:52:17/2026-12-23T10:28:27",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-v4.1-flash-1017",
#     "contribution": {
#       "value": 7,
#       "units": "%"
#       }
#     }
#   ]
#

"""
Integration tests for Docker bind mount support with file:// data resources.

Tests that a file:// data resource is correctly linked to a
DockerBindMountStorageReservation and that the resulting bind mount is
passed to the Docker container at runtime.

Requires:
  - A running Calycopis broker service with the 'docker' profile active.
  - The CONTAINER_HOST environment variable set in the broker environment.
  - The calycopis_schema_client Python package installed.
  - A local test file accessible to the broker at the host path listed for
    'random.dat' in /etc/calycopis/testing.yaml (see conftest.py).

Usage:
  pytest tests/python/docker/test_docker_bind_mount.py -v
  CALYCOPIS_URL=http://host:port pytest tests/python/docker/test_docker_bind_mount.py -v

Timeouts:
  PHASE_TIMEOUT controls how long (seconds) the tests wait for a session
  to transition between phases.  Default is 120 s, which is long enough
  to cover the broker's processing loop interval plus container pull time.
"""

from datetime import datetime, timezone

import docker
import pytest

from calycopis_openapi_client.models import (
    IvoaExecutionRequest,
    IvoaOfferSetResponse,
    IvoaSimpleExecutionSessionPhase,
)
from calycopis_openapi_client.models.ivoa_docker_image_spec import IvoaDockerImageSpec
from calycopis_openapi_client.models.ivoa_simple_compute_cores import IvoaSimpleComputeCores
from calycopis_openapi_client.models.ivoa_simple_compute_memory import IvoaSimpleComputeMemory
from calycopis_openapi_client.models.ivoa_component_metadata import IvoaComponentMetadata
from calycopis_openapi_client.wrappers import (
    DockerContainer,
    SimpleComputeResource,
    SimpleDataResource,
    SimpleVolumeMount,
)

from calycopis_conftest import (
    CONTAINER_HOST,
    phase_timeout,
    get_host_path_for_testdata,
)


# ---------------------------------------------------------------------------
# Configuration
# ---------------------------------------------------------------------------

# The host path of the test data file to bind-mount, from
# /etc/calycopis/testing.yaml (the 'random.dat' entry).
BIND_MOUNT_HOST_PATH = get_host_path_for_testdata()

PHASE_TIMEOUT = phase_timeout(120)

CANTLIEI_IMAGE = "ghcr.io/zarquan/heliophorus-cantliei:sha-831ee57"
CANTLIEI_DIGEST = "sha256:6e495692cc6f1cae2023f261f433d4691aa70b19416730f8301e45fbb74bc526"


# ---------------------------------------------------------------------------
# Fixtures
# ---------------------------------------------------------------------------

@pytest.fixture(scope="module")
def docker_client() -> docker.DockerClient:
    """Create a shared Docker/Podman client for container inspection."""
    return docker.DockerClient(base_url=CONTAINER_HOST)


# ---------------------------------------------------------------------------
# Helper functions
# ---------------------------------------------------------------------------

def _find_container_by_image(
    docker_client: docker.DockerClient,
    image_substr: str,
    created_after: datetime,
):
    """Find the most recently created container whose image matches
    *image_substr* and that was created after *created_after*.

    Returns the docker Container object, or None.
    """
    for container in docker_client.containers.list(all=True):
        tags = container.image.tags if container.image.tags else []
        if not any(image_substr in t for t in tags):
            continue
        created_str = container.attrs.get("Created", "")
        try:
            created_dt = datetime.fromisoformat(
                created_str.replace("Z", "+00:00")
            )
        except (ValueError, TypeError):
            continue
        if created_dt >= created_after:
            return container
    return None


def _make_bind_mount_request(
    name: str = "bind-mount-test",
    pause_seconds: int = 10,
    file_url: str = None,
) -> IvoaExecutionRequest:
    """Create an IvoaExecutionRequest with a file:// data resource and a bind mount volume.

    This produces a request equivalent to the curl test in the notes file:
    an executable + a file:// data resource + a compute resource with a
    volume mount referencing the data resource.
    """
    if file_url is None:
        file_url = f"file://{BIND_MOUNT_HOST_PATH}"

    return IvoaExecutionRequest(
        executable=DockerContainer(
            meta=IvoaComponentMetadata(name=f"{name}-exec"),
            image=IvoaDockerImageSpec(
                locations=[CANTLIEI_IMAGE],
                digest=CANTLIEI_DIGEST,
            ),
            command=[str(pause_seconds), "0"],
        ),
        data=[
            SimpleDataResource(
                meta=IvoaComponentMetadata(name=f"{name}-data"),
                location=file_url,
            ),
        ],
        compute=SimpleComputeResource(
            meta=IvoaComponentMetadata(name=f"{name}-compute"),
            volumes=[
                SimpleVolumeMount(
                    resource=f"{name}-data",
                    path="/input",
                    mode="READONLY",
                ),
            ],
        ),
    )


# ===========================================================================
# Offer-set creation tests
# ===========================================================================

class TestBindMountOfferSet:
    """
    Tests that the offer-set endpoint correctly handles file:// data
    resources and creates the expected storage and volume entities.
    """

    def test_offerset_with_file_data_returns_yes(self, client):
        """
        An offer-set request with a file:// data resource should
        return result=YES with at least one offer.
        """
        request = _make_bind_mount_request("bind-offerset")
        response = client.submit_execution(request, follow_redirect=True)
        assert response.result == "YES", (
            f"Expected YES, got {response.result}"
        )
        assert response.offers is not None
        assert len(response.offers) > 0

    def test_offerset_offer_has_storage(self, client):
        """
        The offer should include a storage resource created for
        the bind mount (named 'BindMount' by the linker).
        """
        request = _make_bind_mount_request("bind-storage")
        response = client.submit_execution(request, follow_redirect=True)
        offer = response.offers[0]
        assert offer.storage is not None, (
            "Offer should include storage resources"
        )
        assert len(offer.storage) > 0, (
            "Offer should have at least one storage resource"
        )
        storage = offer.storage[0]
        assert storage.size is not None, (
            "Bind-mounted storage should carry the default size"
        )
        assert storage.size.min == 1, (
            f"Expected default minimum size 1, got {storage.size.min}"
        )
        assert storage.size.max == 1, (
            f"Expected default maximum size 1, got {storage.size.max}"
        )

    def test_offerset_offer_has_volume_mount(self, client):
        """
        The offer's compute resource should include a volume mount
        linking the data resource to the /input path.
        """
        request = _make_bind_mount_request("bind-volume")
        response = client.submit_execution(request, follow_redirect=True)
        offer = response.offers[0]
        assert offer.compute is not None, "Offer should have compute"
        assert offer.compute.volumes is not None, (
            "Compute should have volumes"
        )
        assert len(offer.compute.volumes) > 0, (
            "Compute should have at least one volume mount"
        )
        volume = offer.compute.volumes[0]
        assert volume.path == "/input", (
            f"Volume mount path should be /input, got {volume.path}"
        )
        assert volume.mode == "READONLY", (
            f"Volume mount mode should be READONLY, got {volume.mode}"
        )


# ===========================================================================
# Invalid location tests — the broker must reject these before creating a
# session, rather than building an empty bind mount.
# ===========================================================================

class TestBindMountInvalidLocation:
    """
    A file:// data location must name an absolute host path. A null or
    blank location, and file:// URIs without a usable path, must be
    rejected with a message.
    """

    @pytest.mark.parametrize(
        "location, expected_kind",
        [
            (None, "urn:missing-required-value"),
            ("", "urn:missing-required-value"),
            ("   ", "urn:missing-required-value"),
            ("file://", "urn:invalid-value"),
            ("file://None", "urn:invalid-value"),
            ("file:///", "urn:invalid-value"),
            ("file://relative", "urn:invalid-value"),
        ],
    )
    def test_invalid_location_is_rejected(self, client, location, expected_kind):
        request = _make_bind_mount_request("bind-invalid")
        request.data[0].location = location

        response = client.submit_execution(request, follow_redirect=True)

        assert response.result == "NO", (
            f"Location [{location!r}] should be rejected, got "
            f"{response.result}"
        )
        assert not response.offers, (
            f"Rejected location [{location!r}] should not produce offers"
        )

        messages = response.meta.messages if response.meta else None
        kinds = [message.kind for message in messages or []]
        assert expected_kind in kinds, (
            f"Location [{location!r}] should add [{expected_kind}], got "
            f"{kinds}"
        )


# ===========================================================================
# Lifecycle tests — accepting and processing a bind mount session
# ===========================================================================

class TestBindMountLifecycle:
    """
    Tests that a session with a file:// bind mount progresses through
    the lifecycle after being accepted.

    Each phase transition is guarded by its own timeout so that a
    stuck session is detected quickly rather than hanging for the
    full test duration.
    """

    def test_bind_mount_session_progresses_beyond_accepted(self, client):
        """
        After accepting an offer the session should leave ACCEPTED
        within PHASE_TIMEOUT seconds.  A ComponentNotFoundException
        in the processing loop would leave it stuck at ACCEPTED.
        """
        request = _make_bind_mount_request(
            "bind-lifecycle",
            pause_seconds=30,
        )
        response = client.submit_execution(request, follow_redirect=True)
        assert response.result == "YES"
        assert len(response.offers) > 0

        offer = response.offers[0]
        offer_uuid = offer.meta.uuid

        client.set_session_phase(
            offer_uuid,
            IvoaSimpleExecutionSessionPhase.ACCEPTED,
        )

        result = client.wait_for_phase(
            offer_uuid,
            target_phases=[
                IvoaSimpleExecutionSessionPhase.PREPARING,
                IvoaSimpleExecutionSessionPhase.AVAILABLE,
                IvoaSimpleExecutionSessionPhase.RUNNING,
                IvoaSimpleExecutionSessionPhase.COMPLETED,
                IvoaSimpleExecutionSessionPhase.FAILED,
            ],
            timeout=PHASE_TIMEOUT,
            interval=5.0,
        )
        assert result.phase != IvoaSimpleExecutionSessionPhase.ACCEPTED, (
            f"Session should have progressed beyond ACCEPTED, "
            f"but is still at {result.phase}. This indicates the "
            f"processing loop failed to find a component."
        )

    def test_bind_mount_session_reaches_running(self, client):
        """
        The session should reach RUNNING (container launched) within
        PHASE_TIMEOUT seconds of being accepted.  Guards against the
        preparation stage hanging without launching a container.
        """
        request = _make_bind_mount_request(
            "bind-running",
            pause_seconds=30,
        )
        response = client.submit_execution(request, follow_redirect=True)
        assert response.result == "YES"
        assert len(response.offers) > 0

        offer = response.offers[0]
        offer_uuid = offer.meta.uuid

        client.set_session_phase(
            offer_uuid,
            IvoaSimpleExecutionSessionPhase.ACCEPTED,
        )

        result = client.wait_for_phase(
            offer_uuid,
            target_phases=[
                IvoaSimpleExecutionSessionPhase.RUNNING,
                IvoaSimpleExecutionSessionPhase.COMPLETED,
                IvoaSimpleExecutionSessionPhase.FAILED,
            ],
            timeout=PHASE_TIMEOUT,
            interval=5.0,
        )
        assert result.phase in (
            IvoaSimpleExecutionSessionPhase.RUNNING,
            IvoaSimpleExecutionSessionPhase.COMPLETED,
        ), (
            f"Session should reach RUNNING or COMPLETED, "
            f"got {result.phase}"
        )

    def test_bind_mount_session_completes(self, client):
        """
        A session with a file:// bind mount should progress all the
        way to COMPLETED.  Uses a short container duration (10 s) and
        a per-phase timeout so a stuck transition is caught quickly.
        """
        request = _make_bind_mount_request(
            "bind-complete",
            pause_seconds=10,
        )
        response = client.submit_execution(request, follow_redirect=True)
        assert response.result == "YES"
        assert len(response.offers) > 0

        offer = response.offers[0]
        offer_uuid = offer.meta.uuid

        client.set_session_phase(
            offer_uuid,
            IvoaSimpleExecutionSessionPhase.ACCEPTED,
        )

        phase_sequence = [
            (
                "ACCEPTED -> PREPARING",
                [
                    IvoaSimpleExecutionSessionPhase.PREPARING,
                    IvoaSimpleExecutionSessionPhase.AVAILABLE,
                    IvoaSimpleExecutionSessionPhase.RUNNING,
                    IvoaSimpleExecutionSessionPhase.COMPLETED,
                    IvoaSimpleExecutionSessionPhase.FAILED,
                ],
            ),
            (
                "PREPARING -> RUNNING",
                [
                    IvoaSimpleExecutionSessionPhase.RUNNING,
                    IvoaSimpleExecutionSessionPhase.COMPLETED,
                    IvoaSimpleExecutionSessionPhase.FAILED,
                ],
            ),
            (
                "RUNNING -> COMPLETED",
                [
                    IvoaSimpleExecutionSessionPhase.COMPLETED,
                    IvoaSimpleExecutionSessionPhase.FAILED,
                ],
            ),
        ]

        for label, targets in phase_sequence:
            result = client.wait_for_phase(
                offer_uuid,
                target_phases=targets,
                timeout=PHASE_TIMEOUT,
                interval=5.0,
            )
            if result.phase == IvoaSimpleExecutionSessionPhase.FAILED:
                pytest.fail(
                    f"Session FAILED during {label} transition"
                )
            if result.phase == IvoaSimpleExecutionSessionPhase.COMPLETED:
                break

        assert result.phase == IvoaSimpleExecutionSessionPhase.COMPLETED, (
            f"Session should reach COMPLETED, got {result.phase}"
        )


# ===========================================================================
# Container inspection tests — verify bind mounts via Docker/Podman API
# ===========================================================================

class TestBindMountContainerInspection:
    """
    Uses the Docker Python API to inspect the actual container created
    by the broker and verify that the bind mount is present with the
    correct source path, destination path, and access mode.

    The test uses a long pause (120 s) and polls for the container
    while waiting for the RUNNING phase, so that we can inspect the
    container before the broker's release cycle removes it.
    """

    def skip_container_has_bind_mount(self, client, docker_client):
        """
        Submit a bind-mount request, poll for the container via the
        Docker/Podman API while the session reaches RUNNING, then
        verify:
        - The Mounts list contains a bind mount to /input.
        - The mount source is the host file path.
        - The mount is read-only.
        - The HostConfig.Binds array has a matching entry.
        """
        from time import sleep as _sleep

        test_start = datetime.now(timezone.utc)

        request = _make_bind_mount_request(
            "bind-inspect",
            pause_seconds=240,
        )
        response = client.submit_execution(request, follow_redirect=True)
        assert response.result == "YES"
        assert len(response.offers) > 0

        offer = response.offers[0]
        offer_uuid = offer.meta.uuid

        client.set_session_phase(
            offer_uuid,
            IvoaSimpleExecutionSessionPhase.ACCEPTED,
        )

        container = None
        deadline = datetime.now(timezone.utc).timestamp() + PHASE_TIMEOUT
        while datetime.now(timezone.utc).timestamp() < deadline:
            container = _find_container_by_image(
                docker_client,
                "heliophorus-cantliei",
                test_start,
            )
            if container is not None:
                break
            _sleep(5.0)

        assert container is not None, (
            "Could not find a heliophorus-cantliei container "
            f"created after {test_start.isoformat()}"
        )

        container.reload()

        mounts = container.attrs.get("Mounts", [])
        bind_mounts = [m for m in mounts if m.get("Type") == "bind"]

        assert len(bind_mounts) > 0, (
            f"Container {container.short_id} has no bind mounts. "
            f"HostConfig.Binds="
            f"{container.attrs.get('HostConfig', {}).get('Binds', [])}  "
            f"Mounts={mounts}"
        )

        mount = bind_mounts[0]
        assert mount["Destination"] == "/input", (
            f"Bind mount destination should be /input, "
            f"got {mount['Destination']}"
        )
        assert mount["Source"] == BIND_MOUNT_HOST_PATH, (
            f"Bind mount source should be {BIND_MOUNT_HOST_PATH}, "
            f"got {mount['Source']}"
        )
        assert mount.get("RW") is False, (
            f"Bind mount should be read-only (RW=False), "
            f"got RW={mount.get('RW')}"
        )

        binds = container.attrs.get("HostConfig", {}).get("Binds", [])
        matching = [
            b for b in binds
            if "/input" in b and BIND_MOUNT_HOST_PATH in b
        ]
        assert len(matching) > 0, (
            f"HostConfig.Binds should contain an entry mapping "
            f"{BIND_MOUNT_HOST_PATH} to /input, "
            f"got Binds={binds}"
        )
