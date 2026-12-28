<!--
  <meta:header>
    <meta:licence>
      Copyright (c) 2026, University of Manchester (http://www.manchester.ac.uk/)

      This information is free software: you can redistribute it and/or modify
      it under the terms of the GNU General Public License as published by
      the Free Software Foundation, either version 3 of the License, or
      (at your option) any later version.

      This information is distributed in the hope that it will be useful,
      but WITHOUT ANY WARRANTY; without even the implied warranty of
      MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
      GNU General Public License for more details.

      You should have received a copy of the GNU General Public License
      along with this program.  If not, see <http://www.gnu.org/licenses/>.
    </meta:licence>
  </meta:header>

  AIMetrics: [
      {
      "interval": "2026-12-28T14:23:36/2026-12-28T14:24:30",
      "name": "@deepseek-ai/dsh",
      "version": "0.2.2-rc.5",
      "model": "deepseek-flash",
      "contribution": {
        "value": 100,
        "units": "%"
        }
      }
    ]
-->

# Python state-transition tests

The tests in this directory are **not part of the normal Python integration
test run**. The normal run of `tests/python/bin/run-tests.sh` exercises the
`docker` and `mock` suites, and CI does not run the `states` suite. Run these
tests explicitly from `tests/python`, for example:

```bash
pytest -v states/test_storage_reservation_pool.py
```

These tests verify state transitions and stored reservations by reading the
broker database directly, not only through the API responses. They use the
`database` fixture from `conftest.py`, with the datasource settings read from
`/etc/calycopis/database.yaml`. They require:

 * a running broker and PostgreSQL database;
 * the broker configuration under `/etc/calycopis`, including the admin,
   database, pool and testing configuration;
 * the test data volume and its entries in `testing.yaml`.
   `tests/python/bin/config-tests.sh` creates those entries;
 * the Python test requirements installed, including `psycopg`, `PyYAML` and the
   generated Calycopis clients.

Many tests create sessions and reservations and some check database rows
directly. Restart the broker and database when a run needs an empty schema.
Use [`../../../docs/deployment.md`](../../../docs/deployment.md) for the
deployment and broker-start procedures.

## Configuration requirements

The tests have different profile and testing requirements. They skip with a
message naming a missing setting where a test checks its own prerequisites.
The following table records the platform and extra configuration each file
needs.

| Test file | Platform | Additional configuration |
|---|---|---|
| `test_allocation_booking_race.py` | docker | Testing delay enabled. The tests create their own one-GiB storage pools and disable the seeded defaults. |
| `test_atomicity_race.py` | either | One-slot compute race configuration and testing delay. The test never accepts an offer. |
| `test_pool_policies.py` | either | None beyond database and admin access. |
| `test_provisional_storage_pipeline.py` | docker | None. This relies on the Docker platform's automatic volume and bind storage reservations. |
| `test_release_and_abandonment.py` | docker | A short session expiry timeout to run `test_abandoned_storage_offer_expires`; with the default timeout that test skips. |
| `test_reservation_pool.py` | either | None beyond database access. |
| `test_reservation_window.py` | either | One-slot compute race configuration. The test skips without it. |
| `test_session_expiry.py` | either | A short session expiry timeout is recommended; with the default 300s each test takes roughly 5-6 minutes. |
| `test_storage_atomicity_race.py` | docker | Testing delay enabled and normal compute capacity. The tests create their own one-GiB storage pools. |
| `test_storage_reservation_pool.py` | docker | None. This relies on the Docker platform's automatic volume and bind storage reservations. |
| `test_storage_reservation_pool_mock.py` | mock | None. This covers the mock platform's explicit storage path. |
| `test_storage_reservation_size_window.py` | either | None beyond database access. |

`either` means the test does not depend on the platform-specific automatic
storage pipeline. The full non-mock run below used the docker profile.

### Common settings

 * **Testing delay**: set
   `calycopis.broker.testing.enabled: true` and
   `calycopis.broker.testing.delays.booking-query-to-save` to at least 3
   seconds. The verified race runs used 5 seconds.
 * **One-slot compute race configuration**: disable the default compute pool
   and enable one pool with one open-ended allocation of 1 core and 1 GiB. The
   default pool must be disabled or its fallback allocation bids as well. See
   [Running the atomicity race test](../../../docs/deployment.md#running-the-atomicity-race-test)
   for the example `pools.yaml`.
 * **Normal compute capacity**: leave the default compute pool enabled. This is
   what `test_storage_atomicity_race.py` needs; using the one-slot compute pool
   for the storage race tests is not a valid configuration for them.
 * **Short session expiry**: for example
   `--calycopis.broker.timing.session.EXPIRED.timeout=20 --calycopis.broker.timing.session.EXPIRED.polling=1`
   on the broker command line. The expiry tests calculate their deadlines from
   the session's own expiry time, so they work with any timeout, but a shorter
   one makes the run much faster and lets the abandoned-offer test run.

## Last verified run

Last verified on **2026-12-27** against `main` at commit `24355660`, with the
broker started from source under the developer-tools image and a fresh
PostgreSQL database. Commands are run from `tests/python`.

| Command | Broker configuration | Result |
|---|---|---|
| `pytest -v -ra states --ignore=states/test_storage_reservation_pool_mock.py` | docker profile, default pools, testing disabled | 18 passed, 9 skipped |
| `pytest -v -ra states/test_storage_reservation_pool_mock.py states/test_session_expiry.py` | mock profile, `EXPIRED.timeout=20`, polling 1s | 3 passed |
| `pytest -v -ra states/test_release_and_abandonment.py states/test_allocation_booking_race.py states/test_atomicity_race.py states/test_reservation_window.py` | docker profile, one-slot compute race pool, testing delay 5s, `EXPIRED.timeout=20`, polling 1s | 10 passed |
| `pytest -v -ra states/test_storage_atomicity_race.py` | docker profile, normal compute pool, testing delay 5s | 3 passed |

The nine failures recorded in
[issue #274](https://github.com/uksrc/Calycopis-broker/issues/274) all passed
in the first run. They came from running the whole `states` directory against a
mock-profile broker, not from a failure of the tests under their documented
conditions. The nine skips in that run are the tests covered by the last two rows.

A single run that combined the storage atomicity tests with the one-slot
compute race configuration produced three failures. That configuration is not
the one those tests document; with normal compute capacity they pass, as the
last row shows. Every collected state test has a passing run under one of the
configurations above.

Update this section when the suite is next run, recording the date, broker
commit and profile, any special configuration, the command and the result.
