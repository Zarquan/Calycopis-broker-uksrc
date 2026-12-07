/*
 * <meta:header>
 *   <meta:licence>
 *     Copyright (C) 2026 University of Manchester.
 *
 *     This information is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU General Public License as published by
 *     the Free Software Foundation, either version 3 of the License, or
 *     (at your option) any later version.
 *
 *     This information is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     GNU General Public License for more details.
 *
 *     You should have received a copy of the GNU General Public License
 *     along with this software. If not, see <http://www.gnu.org/licenses/>.
 *   </meta:licence>
 * </meta:header>
 *
 * AIMetrics: [
 *     {
 *     "interval": "2026-12-07T15:40:00/2026-12-07T16:25:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.2-rc.5",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 100,
 *       "units": "%"
 *       }
 *     }
 *   ]
 *
 */

package net.ivoa.calycopis.broker.engine.functional.booking.storage.simple;

import java.time.Duration;
import java.util.UUID;

import org.threeten.extra.Interval;

/**
 * The query that decides whether a storage pool can offer a fixed interval.
 *
 * The interval is supplied by the caller, not searched. The query expands the
 * interval into booking blocks and compares the pool's allocations against the
 * live reservations that overlap each block. It returns one offer when every
 * requested block has at least the maximum requested size free.
 *
 * This SQL is vulnerable to injection if a caller passes anything but a UUID
 * and numbers. Every caller does, and the placeholders are substituted here
 * rather than bound, for the same reason as the compute queries: the Spring
 * query handler ignores its parameter map.
 *
 */
public interface SimpleStorageReservationQuery
    {

    /**
     * The database query.
     *
     */
    public static final String DATABASE_QUERY =
        """
        WITH ReservedBlocks AS
            (
            --
            -- One row per live storage reservation made from this pool,
            -- covering the blocks spanned by the hull of its preparing,
            -- available and releasing windows.
            --
            SELECT
                (
                    least(
                        LifecycleComponents.prepare_start_instant_seconds,
                        LifecycleComponents.available_start_instant_seconds,
                        LifecycleComponents.release_start_instant_seconds
                        ) / :blockstep
                ) AS BlockStart,
                (
                    (
                        greatest(
                            LifecycleComponents.prepare_start_instant_seconds
                            + LifecycleComponents.prepare_duration_seconds,
                            LifecycleComponents.available_start_instant_seconds
                            + LifecycleComponents.available_start_duration_seconds
                            + LifecycleComponents.available_duration_seconds,
                            LifecycleComponents.release_start_instant_seconds
                            + LifecycleComponents.release_duration_seconds
                            )
                        + (:blockstep - 1)
                    ) / :blockstep
                ) AS BlockEnd,
                COALESCE(SimpleStorageReservations.maxofferedsize,  SimpleStorageReservations.maxrequestedsize)  AS UsedStorage
            FROM
                AbstractStorageReservations
            JOIN
                LifecycleComponents
            ON
                LifecycleComponents.uuid = AbstractStorageReservations.uuid
            JOIN
                SimpleStorageReservations
            ON
                SimpleStorageReservations.uuid = AbstractStorageReservations.uuid
            JOIN
                SimpleExecutionSessions
            ON
                SimpleExecutionSessions.uuid = AbstractStorageReservations.session
            WHERE
                SimpleExecutionSessions.phase IN ('OFFERED', 'ACCEPTED', 'WAITING', 'PREPARING', 'AVAILABLE', 'RUNNING', 'RELEASING')
            AND
                AbstractStorageReservations.pool = :pool
            ),
        PoolAllocations AS
            (
            --
            -- The allocations of the pool being booked, kept as windows so an
            -- allocation with no end covers every later block.
            --
            SELECT
                Allocations.startseconds AS AllocationStart,
                Allocations.endseconds   AS AllocationEnd,
                Allocations.size         AS AllocationSize
            FROM
                AbstractStorageAllocations AS Allocations
            WHERE
                Allocations.pool = :pool
            ),
        RequestedBlocks AS
            (
            --
            -- Every whole block touched by the required storage interval.
            --
            SELECT
                generate_series AS BlockStart
            FROM
                generate_series(:requeststartblock, :requestendblock - 1)
            ),
        FreeBlocks AS
            (
            --
            -- The pool's free storage in each requested block.
            --
            SELECT
                RequestedBlocks.BlockStart AS BlockStart,
                (
                    COALESCE(
                        (
                        SELECT
                            SUM(PoolAllocations.AllocationSize)
                        FROM
                            PoolAllocations
                        WHERE
                            (PoolAllocations.AllocationStart / :blockstep) <= RequestedBlocks.BlockStart
                        AND
                            (
                                PoolAllocations.AllocationEnd IS NULL
                            OR
                                ((PoolAllocations.AllocationEnd + (:blockstep - 1)) / :blockstep) > RequestedBlocks.BlockStart
                            )
                        ), 0
                    )
                    -
                    COALESCE(
                        (
                        SELECT
                            SUM(ReservedBlocks.UsedStorage)
                        FROM
                            ReservedBlocks
                        WHERE
                            ReservedBlocks.BlockStart <= RequestedBlocks.BlockStart
                        AND
                            ReservedBlocks.BlockEnd > RequestedBlocks.BlockStart
                        ), 0
                    )
                ) AS FreeStorage
            FROM
                RequestedBlocks
            ),
        Fitting AS
            (
            SELECT
                MIN(FreeBlocks.FreeStorage) AS MinFreeStorage
            FROM
                FreeBlocks
            )

        SELECT
            :offerstartseconds AS OfferStart,
            :offerdurationseconds AS OfferDuration,
            :minsize AS MinSize,
            :maxsize AS MaxSize
        FROM
            Fitting
        WHERE
            Fitting.MinFreeStorage >= :maxsize
        LIMIT :querylimit
        """;

    /**
     * Build a database query for one storage pool and one fixed interval.
     *
     */
    public static String build(
        final SimpleStorageResourceCriteria criteria,
        final UUID poolUuid
        ){
        if (criteria == null)
            {
            throw new IllegalArgumentException(
                "A storage reservation query requires criteria"
                );
            }
        if (poolUuid == null)
            {
            throw new IllegalArgumentException(
                "A storage reservation query requires a pool identifier"
                );
            }
        Interval interval = criteria.getStorageInterval();
        if (interval == null)
            {
            throw new IllegalArgumentException(
                "A storage reservation query requires a storage interval"
                );
            }
        if (!interval.getEnd().isAfter(interval.getStart()))
            {
            throw new IllegalArgumentException(
                "A storage reservation query requires a non-empty storage interval"
                );
            }
        Long minSize = criteria.getMinSize();
        Long maxSize = criteria.getMaxSize();
        if ((minSize == null) || (maxSize == null))
            {
            throw new IllegalArgumentException(
                "A storage reservation query requires storage sizes"
                );
            }

        long blockStep = SimpleStorageAllocationQuery.BLOCK_STEP_SECONDS;
        long requestStartBlock = interval.getStart().getEpochSecond() / blockStep;
        long requestEndBlock = (interval.getEnd().getEpochSecond() + blockStep - 1) / blockStep;
        long offerDurationSeconds = Duration.between(
            interval.getStart(),
            interval.getEnd()
            ).getSeconds();

        String query = new String(DATABASE_QUERY);
        query = query.replace(
            ":blockstep",
            String.valueOf(blockStep)
            );
        query = query.replace(
            ":pool",
            "'" + poolUuid.toString() + "'"
            );
        query = query.replace(
            ":requeststartblock",
            String.valueOf(requestStartBlock)
            );
        query = query.replace(
            ":requestendblock",
            String.valueOf(requestEndBlock)
            );
        query = query.replace(
            ":offerstartseconds",
            String.valueOf(interval.getStart().getEpochSecond())
            );
        query = query.replace(
            ":offerdurationseconds",
            String.valueOf(offerDurationSeconds)
            );
        query = query.replace(
            ":minsize",
            String.valueOf(minSize)
            );
        query = query.replace(
            ":maxsize",
            String.valueOf(maxSize)
            );
        query = query.replace(
            ":querylimit",
            String.valueOf(criteria.getOfferLimit())
            );
        return query;
        }
    }
