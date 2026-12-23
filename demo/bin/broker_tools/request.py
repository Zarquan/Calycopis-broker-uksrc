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
#     "timestamp": "2026-06-06T01:36:00",
#     "name": "Cursor CLI",
#     "version": "2026.02.13-41ac335",
#     "model": "Claude 4.6 Opus (Thinking)",
#     "contribution": {
#       "value": 100,
#       "units": "%"
#       }
#     },
#     {
#     "timestamp": "2026-06-06T02:00:00",
#     "name": "Cursor CLI",
#     "version": "2026.02.13-41ac335",
#     "model": "Claude 4.6 Opus (Thinking)",
#     "contribution": {
#       "value": 5,
#       "units": "%"
#       }
#     },
#     {
#     "timestamp": "2026-09-24T15:05:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.1.5-rc.3",
#     "model": "deepseek-v4-flash",
#     "contribution": {
#       "value": 20,
#       "units": "%"
#       }
#     },
#     {
#     "timestamp": "2026-10-06T18:25:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.1.5-rc.3",
#     "model": "deepseek-v4-flash",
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
#       "value": 7,
#       "units": "%"
#       }
#     }
#   ]
#
"""Build IvoaExecutionRequest objects from simple parameters."""

from calycopis_openapi_client.models import IvoaComponentMetadata, IvoaDockerImageSpec, IvoaExecutionRequest
from calycopis_openapi_client.wrappers import DockerContainer, SimpleComputeResource

from broker_tools.digest import DEMO_IMAGE, DEMO_IMAGE_DIGEST, resolve_digest


def parse_cores(spec: str | None) -> dict[str, int] | None:
    """Parse a cores spec like '1:2' into min/max dict."""
    if not spec:
        return None
    parts = spec.split(":")
    if len(parts) != 2:
        raise ValueError(f"Invalid cores spec '{spec}', expected min:max")
    return {"min": int(parts[0]), "max": int(parts[1])}


def build_docker_request(
    name: str,
    image: str,
    command: list[str],
    cores: dict[str, int] | None = None,
    digest: str | None = None,
    resolve: bool = True,
) -> IvoaExecutionRequest:
    """Build a Docker-based IvoaExecutionRequest.

    If *digest* is None and *resolve* is True, the digest is resolved via
    :func:`broker_tools.digest.resolve_digest` (known digests first, then the
    broker probe).  Demo examples normally pass
    :data:`DEMO_IMAGE_DIGEST` explicitly for ``alpine:3.23``.
    """
    image_digest = digest
    if image_digest is None and resolve:
        image_digest = resolve_digest(image)

    if not image_digest:
        raise RuntimeError(
            f"Image digest is required for [{image}]. "
            "Run 'bin/broker digest resolve' or pass --digest."
        )

    executable = DockerContainer(
        meta=IvoaComponentMetadata(name=name),
        image=IvoaDockerImageSpec(locations=[image], digest=image_digest),
        command=command,
    )

    compute = None
    if cores:
        compute = SimpleComputeResource(
            meta=IvoaComponentMetadata(name="compute-001"),
            cores=cores,
        )

    return IvoaExecutionRequest(executable=executable, compute=compute)
