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
#     "timestamp": "2026-11-20T17:13:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.0-rc.2",
#     "model": "deepseek-v4.1-flash-1017",
#     "contribution": {
#       "value": 100,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-22T06:24:04/2026-12-22T08:00:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-v4.1-flash-1017",
#     "contribution": {
#       "value": 20,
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
#

"""
Integration tests for the Prometheus compute and storage pool metrics.

The broker exposes the metrics on the actuator Prometheus endpoint. Each test
creates an isolated pool with a known allocation, waits for the metrics refresh,
and checks the allocated, reserved and available values for that pool.

Requires:
  - A running Calycopis broker with the Prometheus registry.
  - The admin credentials from admin.yaml, which conftest reads.
"""

import re
import time
import urllib.request
import uuid
from datetime import datetime, timedelta, timezone

import pytest

from calycopis_adminapi_client.models import (
    AdminComputeAllocationCreate,
    AdminComputePoolCreate,
    AdminStorageAllocationCreate,
    AdminStoragePoolCreate,
)

METRICS_PATH = "/actuator/prometheus"

CORES_METRIC = "calycopis_compute_pool_cores"
MEMORY_METRIC = "calycopis_compute_pool_memory_bytes"
STORAGE_METRIC = "calycopis_storage_pool_bytes"

BYTES_PER_GIB = 1_073_741_824

METRIC_LINE = re.compile(
    r"^(?P<name>[A-Za-z_:][A-Za-z0-9_:]*)"
    r"(?:\{(?P<labels>[^}]*)\})? "
    r"(?P<value>\S+)$"
)

LABEL = re.compile(
    r'(?P<name>[A-Za-z_][A-Za-z0-9_]*)="(?P<value>(?:[^"\\]|\\.)*)"'
)


def _get_metrics(broker_url):
    """Read the Prometheus endpoint and return (content type, text)."""
    with urllib.request.urlopen(
        broker_url + METRICS_PATH,
        timeout=10
    ) as response:
        return (
            response.headers.get_content_type(),
            response.read().decode("utf-8")
        )


def _parse_samples(text):
    """Parse Prometheus exposition lines into (name, labels, value)."""
    samples = []
    for line in text.splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        match = METRIC_LINE.match(line)
        if match is None:
            continue
        labels = {}
        if match.group("labels"):
            for label in LABEL.finditer(match.group("labels")):
                labels[label.group("name")] = label.group("value")
        try:
            value = float(match.group("value"))
        except ValueError:
            continue
        samples.append((match.group("name"), labels, value))
    return samples


def _metric_value(samples, metric_name, pool_name, state):
    """Find one sample by metric, pool name and state."""
    for name, labels, value in samples:
        if name != metric_name:
            continue
        if labels.get("pool") != pool_name:
            continue
        if labels.get("state") != state:
            continue
        return value
    return None


def _create_pool(admin_client):
    """Create an isolated pool and return its name and identifier."""
    name = "metrics-pool-" + uuid.uuid4().hex[:12]
    pool = admin_client.compute_pools.compute_pool_create(
        AdminComputePoolCreate(
            name=name,
            description="A pool for Prometheus metrics tests.",
        )
    )
    return name, pool.uuid


def _create_allocation(admin_client, pool_uuid, cores, memory_gib):
    """Create an allocation covering the current time."""
    now = datetime.now(timezone.utc)
    admin_client.create_compute_allocation(
        pool_uuid,
        AdminComputeAllocationCreate(
            cores=cores,
            memory=memory_gib,
            start=now - timedelta(hours=1),
            end=now + timedelta(hours=1),
        ),
    )


def _create_storage_pool(admin_client):
    """Create an isolated storage pool and return its name and identifier."""
    name = "storage-metrics-pool-" + uuid.uuid4().hex[:12]
    pool = admin_client.storage_pools.storage_pool_create(
        AdminStoragePoolCreate(
            name=name,
            description="A storage pool for Prometheus metrics tests.",
            storage_class="VOLUME",
        )
    )
    return name, pool.uuid


def _create_storage_allocation(admin_client, pool_uuid, size_gib):
    """Create a storage allocation covering the current time."""
    now = datetime.now(timezone.utc)
    admin_client.create_storage_allocation(
        pool_uuid,
        AdminStorageAllocationCreate(
            size=size_gib,
            start=now - timedelta(hours=1),
            end=now + timedelta(hours=1),
        ),
    )


def test_prometheus_compute_pool_metrics(broker_url, admin_client):
    """The endpoint must expose allocated, reserved and available values."""
    pool_name, pool_uuid = _create_pool(admin_client)
    _create_allocation(
        admin_client,
        pool_uuid,
        cores=7,
        memory_gib=3,
    )

    deadline = time.monotonic() + 45
    last_text = ""
    samples = []

    while time.monotonic() < deadline:
        content_type, last_text = _get_metrics(broker_url)
        assert content_type == "text/plain", (
            f"Expected text/plain from the Prometheus endpoint, got {content_type}"
        )

        samples = _parse_samples(last_text)
        allocated_cores = _metric_value(
            samples,
            CORES_METRIC,
            pool_name,
            "allocated"
        )
        available_cores = _metric_value(
            samples,
            CORES_METRIC,
            pool_name,
            "available"
        )
        if allocated_cores == 7.0 and available_cores == 7.0:
            break

        time.sleep(2)
    else:
        pytest.fail(
            "The compute pool metrics did not appear within 45 seconds. "
            f"Last metrics tail:\n{last_text[-2000:]}"
        )

    assert f"# HELP {CORES_METRIC}" in last_text
    assert f"# TYPE {CORES_METRIC} gauge" in last_text
    assert f"# HELP {MEMORY_METRIC}" in last_text
    assert f"# TYPE {MEMORY_METRIC} gauge" in last_text

    assert _metric_value(
        samples,
        CORES_METRIC,
        pool_name,
        "reserved"
    ) == 0.0
    assert _metric_value(
        samples,
        CORES_METRIC,
        pool_name,
        "available"
    ) == 7.0

    assert _metric_value(
        samples,
        MEMORY_METRIC,
        pool_name,
        "allocated"
    ) == 3 * BYTES_PER_GIB
    assert _metric_value(
        samples,
        MEMORY_METRIC,
        pool_name,
        "reserved"
    ) == 0.0
    assert _metric_value(
        samples,
        MEMORY_METRIC,
        pool_name,
        "available"
    ) == 3 * BYTES_PER_GIB


def test_prometheus_storage_pool_metrics(broker_url, admin_client):
    """The endpoint must expose storage allocated, reserved and available values."""
    pool_name, pool_uuid = _create_storage_pool(admin_client)
    _create_storage_allocation(
        admin_client,
        pool_uuid,
        size_gib=5,
    )

    deadline = time.monotonic() + 45
    last_text = ""
    samples = []

    while time.monotonic() < deadline:
        content_type, last_text = _get_metrics(broker_url)
        assert content_type == "text/plain", (
            f"Expected text/plain from the Prometheus endpoint, got {content_type}"
        )

        samples = _parse_samples(last_text)
        allocated_storage = _metric_value(
            samples,
            STORAGE_METRIC,
            pool_name,
            "allocated"
        )
        available_storage = _metric_value(
            samples,
            STORAGE_METRIC,
            pool_name,
            "available"
        )
        if (
            allocated_storage == 5 * BYTES_PER_GIB
            and available_storage == 5 * BYTES_PER_GIB
        ):
            break

        time.sleep(2)
    else:
        pytest.fail(
            "The storage pool metrics did not appear within 45 seconds. "
            f"Last metrics tail:\n{last_text[-2000:]}"
        )

    assert f"# HELP {STORAGE_METRIC}" in last_text
    assert f"# TYPE {STORAGE_METRIC} gauge" in last_text

    assert _metric_value(
        samples,
        STORAGE_METRIC,
        pool_name,
        "reserved"
    ) == 0.0
    assert _metric_value(
        samples,
        STORAGE_METRIC,
        pool_name,
        "available"
    ) == 5 * BYTES_PER_GIB

    storage_class = None
    for name, labels, value in samples:
        if name != STORAGE_METRIC:
            continue
        if labels.get("pool") != pool_name:
            continue
        if labels.get("state") != "allocated":
            continue
        storage_class = labels.get("storage_class")
        break

    assert storage_class == "VOLUME"
