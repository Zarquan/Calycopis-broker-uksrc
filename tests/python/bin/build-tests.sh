#!/bin/bash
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
# AIMetrics: [
#     {
#     "interval": "2026-12-24T06:52:00/2026-12-24T07:40:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-flash",
#     "contribution": {
#       "value": 10,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-27T06:45:13/2026-12-27T07:14:23",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-flash",
#     "contribution": {
#       "value": 16,
#       "units": "%"
#       }
#     }
#   ]
#
#
# DEPRECATED - the test container is no longer used.
#

    set -euo pipefail

    echo "--------"
    echo "CALYCOPIS_BROKER_VERSION  [${CALYCOPIS_BROKER_VERSION}]"
    echo "CALYCOPIS_OPENAPI_SCHEMA_VERSION [${CALYCOPIS_OPENAPI_SCHEMA_VERSION}]"
    echo "CALYCOPIS_OPENAPI_SPRING_VERSION [${CALYCOPIS_OPENAPI_SPRING_VERSION}]"
    echo "CALYCOPIS_OPENAPI_PYTHON_VERSION [${CALYCOPIS_OPENAPI_PYTHON_VERSION}]"
    echo "CALYCOPIS_ADMINAPI_SCHEMA_VERSION [${CALYCOPIS_ADMINAPI_SCHEMA_VERSION}]"
    echo "CALYCOPIS_ADMINAPI_SPRING_VERSION [${CALYCOPIS_ADMINAPI_SPRING_VERSION}]"
    echo "CALYCOPIS_ADMINAPI_PYTHON_VERSION [${CALYCOPIS_ADMINAPI_PYTHON_VERSION}]"

    echo "CONTAINER_PATH [${CONTAINER_PATH}]"
    echo "CONTAINER_HOST [${CONTAINER_HOST}]"

# -----------------------------------------------------
# Create our test container.
#[user@desktop]

    echo "--------"
    echo "Building test container"

    source "${HOME}/calycopis.env"
    pushd "${CALYCOPIS_CODE}"

        podman build \
            --build-arg "buildtime=$(date '+%Y-%m-%dT%H:%M:%S')" \
            --build-arg "CALYCOPIS_BROKER_VERSION=${CALYCOPIS_BROKER_VERSION}" \
            --build-arg "CALYCOPIS_OPENAPI_SPRING_VERSION=${CALYCOPIS_OPENAPI_SPRING_VERSION}" \
            --build-arg "CALYCOPIS_OPENAPI_PYTHON_VERSION=${CALYCOPIS_OPENAPI_PYTHON_VERSION}" \
            --build-arg "CALYCOPIS_ADMINAPI_SCHEMA_VERSION=${CALYCOPIS_ADMINAPI_SCHEMA_VERSION}" \
            --build-arg "CALYCOPIS_ADMINAPI_SPRING_VERSION=${CALYCOPIS_ADMINAPI_SPRING_VERSION}" \
            --build-arg "CALYCOPIS_ADMINAPI_PYTHON_VERSION=${CALYCOPIS_ADMINAPI_PYTHON_VERSION}" \
            --tag "calycopis/python-tester:latest" \
            --tag "calycopis/python-tester:${CALYCOPIS_BROKER_VERSION}" \
            tests/python

    popd

