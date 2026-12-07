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
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.threeten.extra.Interval;

/**
 * Unit tests for the storage reservation query builder.
 *
 * These tests inspect the SQL rather than execute it against PostgreSQL. They
 * pin the fixed interval, the pool scope, the size source, the live phases and
 * the maximum-size check.
 *
 */
public class SimpleStorageReservationQueryTest
    {

    private static final UUID POOL = UUID.fromString(
        "33333333-3333-4333-8333-333333333333"
        );

    private static final Interval INTERVAL = Interval.of(
        Instant.parse("2026-12-07T16:00:00Z"),
        Duration.ofHours(1)
        );

    private SimpleStorageResourceCriteria makeCriteria()
        {
        SimpleStorageResourceCriteria criteria = Mockito.mock(
            SimpleStorageResourceCriteria.class
            );
        Mockito.when(
            criteria.getStorageInterval()
            ).thenReturn(
                INTERVAL
                );
        Mockito.when(
            criteria.getMinSize()
            ).thenReturn(
                10L
                );
        Mockito.when(
            criteria.getMaxSize()
            ).thenReturn(
                20L
                );
        Mockito.when(
            criteria.getOfferLimit()
            ).thenReturn(
                4
                );
        return criteria;
        }

    /**
     * Every placeholder must be substituted.
     *
     */
    @Test
    public void testBuildSubstitutesAllParameters()
        {
        String query = SimpleStorageReservationQuery.build(
            makeCriteria(),
            POOL
            );
        for (String placeholder : new String[] {
            ":blockstep",
            ":pool",
            ":requeststartblock",
            ":requestendblock",
            ":offerstartseconds",
            ":offerdurationseconds",
            ":minsize",
            ":maxsize",
            ":querylimit"
            })
            {
            Assertions.assertFalse(
                query.contains(placeholder),
                "Query still contains unreplaced placeholder [" + placeholder + "]"
                );
            }
        }

    /**
     * Both the demand and the supply must be scoped to the pool.
     *
     */
    @Test
    public void testBuildScopesDemandAndSupplyToThePool()
        {
        String query = SimpleStorageReservationQuery.build(
            makeCriteria(),
            POOL
            );
        Assertions.assertTrue(
            query.contains("AbstractStorageReservations.pool = '" + POOL + "'"),
            "Demand must be filtered to the pool"
            );
        Assertions.assertTrue(
            query.contains("Allocations.pool = '" + POOL + "'"),
            "Supply must be filtered to the pool"
            );
        }

    /**
     * The demand must use the live session phases and the offered size.
     *
     */
    @Test
    public void testBuildReadsLiveReservationsAndOfferedSize()
        {
        String query = SimpleStorageReservationQuery.build(
            makeCriteria(),
            POOL
            );
        Assertions.assertTrue(
            query.contains("'OFFERED', 'ACCEPTED', 'WAITING', 'PREPARING', 'AVAILABLE', 'RUNNING', 'RELEASING'"),
            "Query must use the live session phases"
            );
        Assertions.assertTrue(
            query.contains("SimpleStorageReservations.maxofferedsize"),
            "Query must prefer the offered storage size"
            );
        Assertions.assertTrue(
            query.contains("SimpleStorageReservations.maxrequestedsize"),
            "Query must fall back to the requested storage size"
            );
        }

    /**
     * The query must check every block in the fixed interval and require the
     * maximum size to fit.
     *
     */
    @Test
    public void testBuildChecksEveryRequestedBlock()
        {
        String query = SimpleStorageReservationQuery.build(
            makeCriteria(),
            POOL
            );
        Assertions.assertTrue(
            query.contains("generate_series"),
            "Query must expand the requested interval over whole blocks"
            );
        Assertions.assertTrue(
            query.contains("MIN(FreeBlocks.FreeStorage)"),
            "Query must take the least free storage across the interval"
            );
        Assertions.assertTrue(
            query.contains("Fitting.MinFreeStorage >= 20"),
            "Query must require the maximum size to fit"
            );
        Assertions.assertTrue(
            query.contains("LIMIT 4"),
            "Query must apply the criteria offer limit"
            );
        }

    /**
     * The offer interval is the exact requested interval, not a block-rounded
     * window.
     *
     */
    @Test
    public void testBuildKeepsTheFixedOfferInterval()
        {
        String query = SimpleStorageReservationQuery.build(
            makeCriteria(),
            POOL
            );
        Assertions.assertTrue(
            query.contains("OfferStart"),
            "Query must return the offer start column"
            );
        Assertions.assertTrue(
            query.contains(String.valueOf(INTERVAL.getStart().getEpochSecond())),
            "Query must return the exact requested start"
            );
        Assertions.assertTrue(
            query.contains(String.valueOf(INTERVAL.toDuration().getSeconds())),
            "Query must return the exact requested duration"
            );
        }

    /**
     * The class must not appear in the SQL; the pool fixes it.
     *
     */
    @Test
    public void testBuildHasNoClassPredicate()
        {
        String query = SimpleStorageReservationQuery.build(
            makeCriteria(),
            POOL
            );
        Assertions.assertFalse(
            query.toLowerCase().contains("storageclass"),
            "The storage booking query must not filter on storage class"
            );
        }

    /**
     * A missing or empty interval fails loudly.
     *
     */
    @Test
    public void testBuildRejectsMissingOrEmptyInterval()
        {
        SimpleStorageResourceCriteria noInterval = Mockito.mock(
            SimpleStorageResourceCriteria.class
            );
        Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> SimpleStorageReservationQuery.build(
                noInterval,
                POOL
                )
            );
        SimpleStorageResourceCriteria empty = Mockito.mock(
            SimpleStorageResourceCriteria.class
            );
        Mockito.when(
            empty.getStorageInterval()
            ).thenReturn(
                Interval.of(
                    Instant.parse("2026-12-07T16:00:00Z"),
                    Duration.ZERO
                    )
                );
        Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> SimpleStorageReservationQuery.build(
                empty,
                POOL
                )
            );
        }
    }
