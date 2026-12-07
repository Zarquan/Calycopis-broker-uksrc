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

import java.sql.ResultSet;
import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.threeten.extra.Interval;

import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntity;

/**
 * Unit tests for the storage offer bean.
 *
 */
public class SimpleStorageOfferBeanTest
    {

    private static final Instant OFFER_START = Instant.parse("2026-12-07T16:00:00Z");

    private static final Duration OFFER_DURATION = Duration.ofHours(1);

    private static final Interval OFFER_INTERVAL = Interval.of(
        OFFER_START,
        OFFER_DURATION
        );

    private SimpleStorageOfferBean makeOffer()
        {
        return new SimpleStorageOfferBean(
            "offer-0",
            OFFER_INTERVAL,
            OFFER_DURATION,
            10L,
            20L,
            null,
            null
            );
        }

    /**
     * A raw row keeps its interval and sizes and has no pool or class.
     *
     */
    @Test
    public void testRawOfferHasNoPoolOrClass()
        {
        SimpleStorageOfferBean offer = makeOffer();
        Assertions.assertEquals(
            OFFER_INTERVAL,
            offer.getOfferStartInterval()
            );
        Assertions.assertEquals(
            OFFER_DURATION,
            offer.getOfferDuration()
            );
        Assertions.assertEquals(
            10L,
            offer.getMinSize()
            );
        Assertions.assertEquals(
            20L,
            offer.getMaxSize()
            );
        Assertions.assertNull(
            offer.getPool()
            );
        Assertions.assertNull(
            offer.getStorageClass()
            );
        }

    /**
     * Stamping preserves the interval and sizes and takes the class from the
     * pool.
     *
     */
    @Test
    public void testStampingUsesPoolClass()
        {
        SimpleStorageResourcePoolEntity pool = new SimpleStorageResourcePoolEntity(
            "bind-pool",
            "bind-pool",
            StorageClass.BIND
            );
        SimpleStorageOfferBean stamped = SimpleStorageOfferBean.withPoolAndClass(
            makeOffer(),
            pool
            );
        Assertions.assertSame(
            pool,
            stamped.getPool()
            );
        Assertions.assertEquals(
            StorageClass.BIND,
            stamped.getStorageClass()
            );
        Assertions.assertEquals(
            OFFER_INTERVAL,
            stamped.getOfferStartInterval()
            );
        Assertions.assertEquals(
            10L,
            stamped.getMinSize()
            );
        Assertions.assertEquals(
            20L,
            stamped.getMaxSize()
            );
        }

    /**
     * An offer that already carries a different class cannot be stamped.
     *
     */
    @Test
    public void testStampingRejectsClassMismatch()
        {
        SimpleStorageResourcePoolEntity pool = new SimpleStorageResourcePoolEntity(
            "bind-pool",
            "bind-pool",
            StorageClass.BIND
            );
        SimpleStorageOfferBean volumeOffer = new SimpleStorageOfferBean(
            "offer-0",
            OFFER_INTERVAL,
            OFFER_DURATION,
            10L,
            20L,
            null,
            StorageClass.VOLUME
            );
        Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> SimpleStorageOfferBean.withPoolAndClass(
                volumeOffer,
                pool
                )
            );
        }

    /**
     * The row mapper reads the query's offer columns.
     *
     */
    @Test
    public void testCreateFromResultSet()
    throws Exception
        {
        ResultSet resultSet = Mockito.mock(
            ResultSet.class
            );
        Mockito.when(
            resultSet.getLong("OfferStart")
            ).thenReturn(
                OFFER_START.getEpochSecond()
                );
        Mockito.when(
            resultSet.getLong("OfferDuration")
            ).thenReturn(
                OFFER_DURATION.getSeconds()
                );
        Mockito.when(
            resultSet.getLong("MinSize")
            ).thenReturn(
                10L
                );
        Mockito.when(
            resultSet.getLong("MaxSize")
            ).thenReturn(
                20L
                );
        SimpleStorageOfferBean offer = SimpleStorageOfferBean.create(
            resultSet,
            0
            );
        Assertions.assertEquals(
            OFFER_START,
            offer.getOfferStartInstant()
            );
        Assertions.assertEquals(
            OFFER_DURATION,
            offer.getOfferDuration()
            );
        Assertions.assertEquals(
            10L,
            offer.getMinSize()
            );
        Assertions.assertEquals(
            20L,
            offer.getMaxSize()
            );
        Assertions.assertNull(
            offer.getPool()
            );
        Assertions.assertNull(
            offer.getStorageClass()
            );
        }
    }
