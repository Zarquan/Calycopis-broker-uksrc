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
#     "timestamp": "2026-10-20T11:57:26",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.0-rc.2",
#     "model": "deepseek-flash",
#     "contribution": {
#       "value": 100,
#       "units": "%"
#       }
#     },
#     {
#     "timestamp": "2026-12-22T11:10:00",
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
#       "value": 9,
#       "units": "%"
#       }
#     }
#   ]
#

"""
Tests for the rejected direct execution problem response.

The /direct endpoint returns an RFC 9457 problem details document for every
rejection. The mock platform's excluded-port validator gives a deterministic
rejection without needing a real container.

Requires the mock platform.
"""

import base64
import json
import urllib.error
import urllib.request

import pytest

from calycopis_openapi_client.models.ivoa_component_metadata import IvoaComponentMetadata
from calycopis_openapi_client.models.ivoa_docker_image_spec import IvoaDockerImageSpec
from calycopis_openapi_client.models.ivoa_docker_internal_port import IvoaDockerInternalPort
from calycopis_openapi_client.models.ivoa_docker_network_port import IvoaDockerNetworkPort
from calycopis_openapi_client.models.ivoa_docker_network_spec import IvoaDockerNetworkSpec
from calycopis_openapi_client.models.ivoa_execution_request import IvoaExecutionRequest
from calycopis_openapi_client.wrappers import DockerContainer


BROKER_URL = None

PROBLEM_TYPE = "application/problem+json"
EXECUTION_REJECTED = "urn:ivoa:calycopis:error:execution-rejected"


@pytest.fixture(autouse=True)
def _use_broker_url(broker_url):
    """Make the broker URL available to the raw HTTP helpers."""
    global BROKER_URL
    BROKER_URL = broker_url


def _make_rejected_request() -> IvoaExecutionRequest:
    """A request rejected by the mock validator's excluded port path."""
    return IvoaExecutionRequest(
        executable=DockerContainer(
            meta=IvoaComponentMetadata(name="direct-problem-details"),
            image=IvoaDockerImageSpec(
                locations=["ghcr.io/ivoa/oligia-webtop:ubuntu-2022.01.13"],
                digest="sha256:abcdef1234567890abcdef1234567890abcdef1234567890abcdef1234567890",
            ),
            network=IvoaDockerNetworkSpec(
                ports=[
                    IvoaDockerNetworkPort(
                        access=True,
                        protocol="HTTP",
                        path="/badpath",
                        internal=IvoaDockerInternalPort(port=8080),
                    ),
                ]
            ),
        ),
    )


def _post_direct(username: str, password: str, request: IvoaExecutionRequest):
    """POST the request to /direct and return status, headers and body."""
    token = base64.b64encode(
        f"{username}:{password}".encode("utf-8")
    ).decode("utf-8")
    body = json.dumps(
        request.to_dict()
    ).encode("utf-8")
    http_request = urllib.request.Request(
        f"{BROKER_URL}/direct",
        data=body,
        method="POST",
    )
    http_request.add_header("Content-Type", "application/json")
    http_request.add_header("Accept", "application/json")
    http_request.add_header("Authorization", f"Basic {token}")
    try:
        with urllib.request.urlopen(http_request, timeout=10) as response:
            return response.status, response.headers, response.read().decode("utf-8")
    except urllib.error.HTTPError as error:
        return error.code, error.headers, error.read().decode("utf-8")


def test_rejected_direct_execution_returns_problem(alice_creds):
    """A rejected direct execution returns an execution-rejected problem."""
    status, headers, body = _post_direct(
        alice_creds["username"],
        alice_creds["password"],
        _make_rejected_request(),
    )
    assert status == 400, f"Expected HTTP 400, got {status}"
    assert headers.get_content_type() == PROBLEM_TYPE, (
        f"Expected {PROBLEM_TYPE}, got {headers.get('Content-Type')}"
    )
    data = json.loads(body)
    assert data["type"] == EXECUTION_REJECTED, (
        f"Expected {EXECUTION_REJECTED}, got {data.get('type')}"
    )
    assert data["status"] == 400, (
        f"Expected problem status 400, got {data.get('status')}"
    )
    assert data["title"] == "Execution request rejected", (
        f"Unexpected problem title: {data.get('title')}"
    )
    assert data["instance"] == "/direct", (
        f"Unexpected problem instance: {data.get('instance')}"
    )
    assert data.get("detail"), "The problem must explain why the request was rejected"
    assert data.get("messages"), (
        "The problem must carry the failed session messages"
    )
    assert "meta" not in data, (
        "The rejected direct response must not be the old failed-session body"
    )
