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
#     "timestamp": "2026-09-05T12:41:19",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.1.1-rc.2",
#     "model": "deepseek-v4-flash",
#     "contribution": {
#       "value": 100,
#       "units": "%"
#       }
#     },
#     {
#     "timestamp": "2026-09-14T11:11:41",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.1.1-rc.2",
#     "model": "deepseek-v4-flash",
#     "contribution": {
#       "value": 20,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-10-15T06:20:00/2026-10-15T07:50:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.0-rc.2",
#     "model": "deepseek-flash",
#     "contribution": {
#       "value": 15,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-10-16T04:45:00/2026-10-16T05:35:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.0-rc.2",
#     "model": "deepseek-flash",
#     "contribution": {
#       "value": 5,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-10-16T14:40:00/2026-10-16T16:30:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.0-rc.2",
#     "model": "deepseek-flash",
#     "contribution": {
#       "value": 20,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-11-16T05:14:00/2026-11-16T05:40:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.0-rc.2",
#     "model": "deepseek-v4.1-flash-1017",
#     "contribution": {
#       "value": 10,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-11-17T18:30:00/2026-11-17T18:50:00",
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
#       "value": 20,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-02T05:03:36/2026-12-02T05:55:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.0-rc.2",
#     "model": "deepseek-v4.1-flash-1017",
#     "contribution": {
#       "value": 10,
#       "units": "%"
#       }
#     }
#     },
#     {
#     "interval": "2026-12-09T06:45:00/2026-12-09T07:35:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-v4.1-flash-1017",
#     "contribution": {
#       "value": 5,
#       "units": "%"
#       }
#     },
#     {
#     "interval": "2026-12-09T18:00:00/2026-12-09T20:00:00",
#     "name": "@deepseek-ai/dsh",
#     "version": "0.2.2-rc.5",
#     "model": "deepseek-v4.1-flash-1017",
#     "contribution": {
#       "value": 10,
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
#     }]
#

"""
Pytest fixtures for the state-transition tests in tests/python/states.

Tests in this directory verify session/component state transitions and are
allowed to access the broker database directly using a Python database client
(see AGENTS.md). The datasource settings are read from
/etc/calycopis/database.yaml by the shared conftest.py (see
``datasource_config``), which can be overridden with the
CALYCOPIS_DATABASE_YAML and CALYCOPIS_DB_HOST environment variables.
"""

import psycopg
import pytest

from calycopis_conftest import LIVE_SESSION_PHASES, datasource_config


class StateDatabase:
    """
    Read-only helpers used by the state-transition tests to verify
    session/component state transitions directly in the broker database.
    """

    def __init__(self, connection):
        self._connection = connection

    def _select_one(self, sql, parameters):
        cursor = self._connection.cursor()
        try:
            cursor.execute(sql, parameters)
            row = cursor.fetchone()
            return row[0] if row is not None else None
        finally:
            cursor.close()

    def _select_all(self, sql, parameters):
        cursor = self._connection.cursor()
        try:
            cursor.execute(sql, parameters)
            return cursor.fetchall()
        finally:
            cursor.close()

    def session_phase(self, session_uuid):
        """The stored phase of a SimpleExecutionSessionEntity row."""
        return self._select_one(
            """
            SELECT
                phase
            FROM
                simpleexecutionsessions
            WHERE
                uuid = %s
            """,
            (session_uuid,),
        )

    def set_session_phase(self, session_uuid, phase):
        """
        Set a session phase directly in the database for a regression test.

        This bypasses broker validation deliberately. The broker's next
        transactional refresh must observe this change, rather than a cached
        managed instance.
        """
        cursor = self._connection.cursor()
        try:
            cursor.execute(
                """
                UPDATE
                    simpleexecutionsessions
                SET
                    phase = %s
                WHERE
                    uuid = %s
                """,
                (phase, session_uuid),
            )
            self._connection.commit()
        finally:
            cursor.close()

    def sessions_for_offerset(self, offerset_uuid):
        """The sessions whose parent offer set is the given identifier."""
        return self._select_all(
            """
            SELECT
                s.uuid,
                s.phase
            FROM
                simpleexecutionsessions s
            JOIN
                abstractexecutionsessions a
            ON
                a.uuid = s.uuid
            WHERE
                a.offerset = %s
            """,
            (offerset_uuid,),
        )

    def default_pool_uuid(self):
        """The identifier of the seeded default compute pool."""
        return self._select_one(
            """
            SELECT
                p.uuid
            FROM
                abstractcomputeresourcepools p
            JOIN
                components c
            ON
                c.uuid = p.uuid
            WHERE
                c.name = 'default'
            """,
            (),
        )

    def reservation_pool(self, session_uuid):
        """The stored compute pool of a session's compute reservation."""
        return self._select_one(
            """
            SELECT
                ac.pool
            FROM
                abstractcomputereservations ac
            WHERE
                ac.session = %s
            """,
            (session_uuid,),
        )

    def storage_pool_uuid(self, name):
        """The identifier of a seeded storage pool, by name."""
        return self._select_one(
            """
            SELECT
                p.uuid
            FROM
                abstractstorageresourcepools p
            JOIN
                components c
            ON
                c.uuid = p.uuid
            WHERE
                c.name = %s
            """,
            (name,),
        )

    def storage_reservation_pool(self, session_uuid):
        """The stored storage pool of a session's storage reservation."""
        return self._select_one(
            """
            SELECT
                s.pool
            FROM
                abstractstoragereservations s
            WHERE
                s.session = %s
            """,
            (session_uuid,),
        )

    def storage_reservation_class(self, session_uuid):
        """The stored storage class of a session's storage reservation."""
        return self._select_one(
            """
            SELECT
                s.storageclass
            FROM
                abstractstoragereservations s
            WHERE
                s.session = %s
            """,
            (session_uuid,),
        )

    def live_storage_reservation_sessions(self, pool_uuid):
        """
        The sessions whose live storage reservation belongs to a pool.

        This mirrors the storage pool's live reservation view: the reservation
        is attributed to the pool, and the session phase is one the booking
        query counts.
        """
        phases = ", ".join(["%s"] * len(LIVE_SESSION_PHASES))
        rows = self._select_all(
            f"""
            SELECT
                s.session
            FROM
                abstractstoragereservations s
            JOIN
                simpleexecutionsessions e
            ON
                e.uuid = s.session
            WHERE
                s.pool = %s
            AND
                e.phase IN ({phases})
            """,
            (pool_uuid, *LIVE_SESSION_PHASES),
        )
        return [str(row[0]) for row in rows]

    def storage_reservation_pool_column_is_not_null(self):
        """True when the storage pool column exists and is NOT NULL."""
        return self._select_one(
            """
            SELECT
                count(*)
            FROM
                information_schema.columns
            WHERE
                table_schema = current_schema()
            AND
                table_name = 'abstractstoragereservations'
            AND
                column_name = 'pool'
            AND
                is_nullable = 'NO'
            """,
            (),
        ) == 1

    def storage_reservation_pool_foreign_key_count(self):
        """The number of foreign keys on the storage pool column."""
        return self._select_one(
            """
            SELECT
                count(*)
            FROM
                pg_constraint c
            JOIN
                pg_class t
            ON
                t.oid = c.conrelid
            JOIN
                pg_attribute a
            ON
                a.attrelid = t.oid
            AND
                a.attnum = ANY(c.conkey)
            WHERE
                t.relname = 'abstractstoragereservations'
            AND
                c.contype = 'f'
            AND
                a.attname = 'pool'
            """,
            (),
        )

    def storage_reservation_class_column_is_not_null(self):
        """True when the storage class column exists and is NOT NULL."""
        return self._select_one(
            """
            SELECT
                count(*)
            FROM
                information_schema.columns
            WHERE
                table_schema = current_schema()
            AND
                table_name = 'abstractstoragereservations'
            AND
                column_name = 'storageclass'
            AND
                is_nullable = 'NO'
            """,
            (),
        ) == 1

    def live_reservation_sessions(self, pool_uuid):
        """
        The sessions whose live compute reservation belongs to a pool.

        This mirrors the pool's live reservation view: the reservation is
        attributed to the pool, and the session phase is one the booking query
        counts.
        """
        phases = ", ".join(["%s"] * len(LIVE_SESSION_PHASES))
        rows = self._select_all(
            f"""
            SELECT
                ac.session
            FROM
                abstractcomputereservations ac
            JOIN
                simpleexecutionsessions s
            ON
                s.uuid = ac.session
            WHERE
                ac.pool = %s
            AND
                s.phase IN ({phases})
            """,
            (pool_uuid, *LIVE_SESSION_PHASES),
        )
        return [str(row[0]) for row in rows]

    def reservation_pool_column_is_not_null(self):
        """True when the reservation's pool column exists and is NOT NULL."""
        return self._select_one(
            """
            SELECT
                count(*)
            FROM
                information_schema.columns
            WHERE
                table_schema = current_schema()
            AND
                table_name = 'abstractcomputereservations'
            AND
                column_name = 'pool'
            AND
                is_nullable = 'NO'
            """,
            (),
        ) == 1

    def reservation_pool_foreign_key_count(self):
        """The number of foreign keys on the reservation's pool column."""
        return self._select_one(
            """
            SELECT
                count(*)
            FROM
                pg_constraint c
            JOIN
                pg_class t
            ON
                t.oid = c.conrelid
            JOIN
                pg_attribute a
            ON
                a.attrelid = t.oid
            AND
                a.attnum = ANY(c.conkey)
            WHERE
                t.relname = 'abstractcomputereservations'
            AND
                c.contype = 'f'
            AND
                a.attname = 'pool'
            """,
            (),
        )

    def expire_request_count(self, session_uuid):
        """
        The number of ExpireSessionRequest rows still queued for a session.
        A processed expire request is deleted, so this should be zero.
        """
        return self._select_one(
            """
            SELECT
                count(*)
            FROM
                processingrequests p
            JOIN
                expiresessionrequests e
            ON
                e.uuid = p.uuid
            JOIN
                sessionprocessingrequests s
            ON
                s.uuid = p.uuid
            WHERE
                s.session = %s
            """,
            (session_uuid,),
        )

    def compute_component_phases(self, session_uuid):
        """
        The stored phases of the compute component linked to a session.
        """
        rows = self._select_all(
            """
            SELECT
                lc.phase
            FROM
                lifecyclecomponents lc
            JOIN
                abstractcomputereservations ac
            ON
                ac.uuid = lc.uuid
            WHERE
                ac.session = %s
            """,
            (session_uuid,),
        )
        return [row[0] for row in rows]

    def release_request_count(self, session_uuid):
        """
        The number of queued component release requests for a session.

        A processed release request is deleted, so this should reach zero once
        the processing loop has consumed the requests.
        """
        return self._select_one(
            """
            SELECT
                count(*)
            FROM
                processingrequests p
            JOIN
                releasecomponentrequests r
            ON
                r.uuid = p.uuid
            JOIN
                componentprocessingrequests c
            ON
                c.uuid = p.uuid
            WHERE
                c.component_uuid IN (
                    SELECT uuid FROM abstractexecutables WHERE session = %s
                    UNION
                    SELECT uuid FROM abstractcomputereservations WHERE session = %s
                    UNION
                    SELECT uuid FROM abstractdataresources WHERE session = %s
                    UNION
                    SELECT uuid FROM abstractstoragereservations WHERE session = %s
                    )
            """,
            (session_uuid, session_uuid, session_uuid, session_uuid),
        )

    def session_component_phases(self, session_uuid):
        """
        The stored phases of every lifecycle component owned by a session.
        """
        rows = self._select_all(
            """
            SELECT
                lc.phase
            FROM
                lifecyclecomponents lc
            JOIN
                abstractexecutables e
            ON
                e.uuid = lc.uuid
            WHERE
                e.session = %s
            UNION ALL
            SELECT
                lc.phase
            FROM
                lifecyclecomponents lc
            JOIN
                abstractcomputereservations c
            ON
                c.uuid = lc.uuid
            WHERE
                c.session = %s
            UNION ALL
            SELECT
                lc.phase
            FROM
                lifecyclecomponents lc
            JOIN
                abstractdataresources d
            ON
                d.uuid = lc.uuid
            WHERE
                d.session = %s
            UNION ALL
            SELECT
                lc.phase
            FROM
                lifecyclecomponents lc
            JOIN
                abstractstoragereservations s
            ON
                s.uuid = lc.uuid
            WHERE
                s.session = %s
            """,
            (session_uuid, session_uuid, session_uuid, session_uuid),
        )
        return [row[0] for row in rows]

    def storage_reservations(self, session_uuid):
        """
        Every stored storage reservation for a session.

        Returns one tuple per reservation with pool, class, sizes and the
        lifecycle schedule, in the order the database returns them.
        """
        rows = self._select_all(
            """
            SELECT
                s.pool,
                s.storageclass,
                z.minrequestedsize,
                z.maxrequestedsize,
                z.minofferedsize,
                z.maxofferedsize,
                lc.prepare_start_instant_seconds,
                lc.prepare_duration_seconds,
                lc.available_start_instant_seconds,
                lc.available_start_duration_seconds,
                lc.available_duration_seconds,
                lc.release_start_instant_seconds,
                lc.release_duration_seconds
            FROM
                abstractstoragereservations s
            JOIN
                lifecyclecomponents lc
            ON
                lc.uuid = s.uuid
            JOIN
                simplestoragereservations z
            ON
                z.uuid = s.uuid
            WHERE
                s.session = %s
            ORDER BY
                s.uuid
            """,
            (session_uuid,),
        )
        return rows

    def storage_reservation(self, session_uuid):
        """
        The first stored storage reservation for a session.

        Returns the four size columns followed by the seven lifecycle
        schedule columns, in this order:
        minrequestedsize, maxrequestedsize, minofferedsize, maxofferedsize,
        prepare_start, prepare_duration, available_start,
        available_start_duration, available_duration, release_start,
        release_duration.
        """
        rows = self._select_all(
            """
            SELECT
                z.minrequestedsize,
                z.maxrequestedsize,
                z.minofferedsize,
                z.maxofferedsize,
                lc.prepare_start_instant_seconds,
                lc.prepare_duration_seconds,
                lc.available_start_instant_seconds,
                lc.available_start_duration_seconds,
                lc.available_duration_seconds,
                lc.release_start_instant_seconds,
                lc.release_duration_seconds
            FROM
                abstractstoragereservations s
            JOIN
                lifecyclecomponents lc
            ON
                lc.uuid = s.uuid
            JOIN
                simplestoragereservations z
            ON
                z.uuid = s.uuid
            WHERE
                s.session = %s
            ORDER BY
                s.uuid
            """,
            (session_uuid,),
        )
        if len(rows) == 0:
            return None
        return rows[0]

    def compute_reservation_schedule(self, session_uuid):
        """
        The lifecycle schedule columns of a session's compute reservation.

        Returns prepare_start, prepare_duration, available_start,
        available_duration, release_start and release_duration.
        """
        rows = self._select_all(
            """
            SELECT
                lc.prepare_start_instant_seconds,
                lc.prepare_duration_seconds,
                lc.available_start_instant_seconds,
                lc.available_duration_seconds,
                lc.release_start_instant_seconds,
                lc.release_duration_seconds
            FROM
                abstractcomputereservations ac
            JOIN
                lifecyclecomponents lc
            ON
                lc.uuid = ac.uuid
            WHERE
                ac.session = %s
            """,
            (session_uuid,),
        )
        if len(rows) == 0:
            return None
        return rows[0]

    def data_prepare_durations(self, session_uuid):
        """
        The stored prepare durations of a session's data resources.
        """
        rows = self._select_all(
            """
            SELECT
                lc.prepare_duration_seconds
            FROM
                abstractdataresources ad
            JOIN
                lifecyclecomponents lc
            ON
                lc.uuid = ad.uuid
            WHERE
                ad.session = %s
            """,
            (session_uuid,),
        )
        return [row[0] for row in rows]

    def max_reserved_cores_per_block(self, block_step_seconds=60):
        """
        The largest number of CPU cores reserved by live sessions in any one
        block of time.

        The reservation is the hull of the preparing, available and releasing
        windows, which is what the booking query reserves (see issue #158), and
        it uses the same block rounding as that query: the start of the hull is
        rounded down to a block boundary and its end is rounded up, so a hull
        that does not sit on block boundaries still counts against every block
        it touches (see issue #154). The live phases are the same set the
        booking query counts, taken from the shared definition in the top level
        conftest.
        """
        phases = ", ".join(f"'{phase}'" for phase in LIVE_SESSION_PHASES)
        return self._select_one(
            f"""
            SELECT
                COALESCE(max(used), 0)
            FROM (
                SELECT
                    sum(cores) AS used
                FROM (
                    SELECT
                        generate_series(
                            (
                                least(
                                    lc.prepare_start_instant_seconds,
                                    lc.available_start_instant_seconds,
                                    lc.release_start_instant_seconds
                                    ) / %s
                            ),
                            (
                                (
                                    greatest(
                                        lc.prepare_start_instant_seconds
                                        + lc.prepare_duration_seconds,
                                        lc.available_start_instant_seconds
                                        + lc.available_start_duration_seconds
                                        + lc.available_duration_seconds,
                                        lc.release_start_instant_seconds
                                        + lc.release_duration_seconds
                                        )
                                    + (%s - 1)
                                ) / %s
                            ) - 1
                            ) AS block,
                        COALESCE(
                            sc.maxofferedcores,
                            sc.maxrequestedcores
                            ) AS cores
                    FROM
                        lifecyclecomponents lc
                    JOIN
                        abstractcomputereservations ac
                    ON
                        ac.uuid = lc.uuid
                    JOIN
                        simplecomputereservations sc
                    ON
                        sc.uuid = lc.uuid
                    JOIN
                        simpleexecutionsessions s
                    ON
                        s.uuid = ac.session
                    WHERE
                        s.phase IN ({phases})
                    ) AS windows
                GROUP BY
                    block
                ) AS per_block
            """,
            (
                block_step_seconds,
                block_step_seconds,
                block_step_seconds,
            ),
        )


@pytest.fixture(scope="session")
def database():
    """
    Session-scoped fixture that provides read-only access to the broker
    database for verifying state transitions.
    """
    connection = psycopg.connect(**datasource_config())
    try:
        yield StateDatabase(connection)
    finally:
        connection.close()
