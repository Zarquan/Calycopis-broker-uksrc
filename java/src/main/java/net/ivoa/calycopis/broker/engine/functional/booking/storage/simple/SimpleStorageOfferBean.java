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
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;

import org.threeten.extra.Interval;

import net.ivoa.calycopis.broker.engine.entities.storage.pool.AbstractStorageResourcePoolEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;
import net.ivoa.calycopis.broker.engine.functional.booking.AbstractResourceOfferBean;

/**
 * A SimpleStorageOffer bean implementation.
 *
 */
public class SimpleStorageOfferBean
extends AbstractResourceOfferBean
implements SimpleStorageOffer
    {

    /**
     * Create a SimpleStorageOfferBean from a JDBC ResultSet.
     *
     */
    public static SimpleStorageOfferBean create(final ResultSet resultSet, int rowNumber)
    throws SQLException
        {
        try {
            return new SimpleStorageOfferBean(
                "offer-" + Integer.toString(rowNumber),
                Interval.of(
                    Instant.ofEpochSecond(
                        resultSet.getLong("OfferStart")
                        ),
                    Duration.ZERO
                    ),
                Duration.ofSeconds(
                    resultSet.getLong("OfferDuration")
                    ),
                resultSet.getLong("MinSize"),
                resultSet.getLong("MaxSize"),
                null,
                null
                );
            }
        catch (IllegalArgumentException ouch)
            {
            throw new SQLException(
                ouch
                );
            }
        }

    /**
     * Copy an offer and stamp it with the storage pool and class it came from.
     *
     * The query handler maps rows without knowing which pool the query was for,
     * so the pool applies this copy to every row before it returns the offer.
     * The interval and sizes are preserved.
     *
     */
    public static SimpleStorageOfferBean withPoolAndClass(
        final SimpleStorageOffer offer,
        final AbstractStorageResourcePoolEntity pool
        ){
        if (pool == null)
            {
            throw new IllegalArgumentException(
                "A storage offer requires a storage pool"
                );
            }
        if ((offer.getStorageClass() != null) && (offer.getStorageClass() != pool.getStorageClass()))
            {
            throw new IllegalArgumentException(
                "Storage offer class [" + offer.getStorageClass() + "] does not match pool class [" + pool.getStorageClass() + "]"
                );
            }
        return new SimpleStorageOfferBean(
            offer.getName(),
            offer.getOfferStartInterval(),
            offer.getOfferDuration(),
            offer.getMinSize(),
            offer.getMaxSize(),
            pool,
            pool.getStorageClass()
            );
        }

    /**
     * Public constructor.
     *
     */
    public SimpleStorageOfferBean(
        final String name,
        final Interval offerStart,
        final Duration offerDuration,
        final Long minSize,
        final Long maxSize,
        final AbstractStorageResourcePoolEntity pool,
        final StorageClass storageClass
        ){
        super(
            name,
            offerStart,
            offerDuration
            );
        this.minSize = minSize;
        this.maxSize = maxSize;
        this.pool = pool;
        this.storageClass = storageClass;
        }

    private final Long minSize;
    @Override
    public Long getMinSize()
        {
        return this.minSize;
        }

    private final Long maxSize;
    @Override
    public Long getMaxSize()
        {
        return this.maxSize;
        }

    private final AbstractStorageResourcePoolEntity pool;
    @Override
    public AbstractStorageResourcePoolEntity getPool()
        {
        return this.pool;
        }

    private final StorageClass storageClass;
    @Override
    public StorageClass getStorageClass()
        {
        return this.storageClass;
        }
    }
