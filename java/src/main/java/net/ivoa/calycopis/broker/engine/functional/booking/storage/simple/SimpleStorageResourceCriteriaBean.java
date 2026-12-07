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

import org.threeten.extra.Interval;

import net.ivoa.calycopis.broker.engine.entities.offerset.OfferSetRequestParserContext;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationValidator;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;
import net.ivoa.calycopis.broker.engine.entities.storage.simple.SimpleStorageReservationEntity;
import net.ivoa.calycopis.openapi.spring.model.IvoaSimpleStorageResource;
import net.ivoa.calycopis.openapi.spring.model.IvoaSimpleStorageSize;

/**
 * Immutable bean implementation of the storage pool selection criteria.
 *
 */
public class SimpleStorageResourceCriteriaBean
implements SimpleStorageResourceCriteria
    {

    private final OfferSetRequestParserContext requestContext;

    private final AbstractStorageReservationValidator.Result resource;

    private final int offerLimit;

    private final Interval storageInterval;

    private final StorageClass storageClass;

    private final Long minSize;

    private final Long maxSize;

    /**
     * Public constructor.
     *
     * The requested sizes are read from the validated storage result, using the
     * same defaults as SimpleStorageReservationEntity. Bind and volume templates
     * that are not simple storage results get the broker default size.
     *
     */
    public SimpleStorageResourceCriteriaBean(
        final OfferSetRequestParserContext requestContext,
        final AbstractStorageReservationValidator.Result resource,
        final int offerLimit,
        final Interval storageInterval
        ){
        if (requestContext == null)
            {
            throw new IllegalArgumentException(
                "A storage booking criteria requires a request context"
                );
            }
        if (resource == null)
            {
            throw new IllegalArgumentException(
                "A storage booking criteria requires a storage result"
                );
            }
        if (storageInterval == null)
            {
            throw new IllegalArgumentException(
                "A storage booking criteria requires a storage interval"
                );
            }
        StorageClass resourceClass = resource.getStorageClass();
        if (resourceClass == null)
            {
            throw new IllegalArgumentException(
                "A storage booking criteria requires a storage class"
                );
            }

        IvoaSimpleStorageSize requested = null;
        if (resource.getObject() instanceof IvoaSimpleStorageResource simple)
            {
            requested = simple.getSize();
            }

        Long min = SimpleStorageReservationEntity.DEFAULT_SIZE_GIB;
        Long max = SimpleStorageReservationEntity.DEFAULT_SIZE_GIB;
        if (requested != null)
            {
            if (requested.getMin() != null)
                {
                min = requested.getMin();
                }
            if (requested.getMax() != null)
                {
                max = requested.getMax();
                }
            else {
                max = min;
                }
            }
        if (max < min)
            {
            max = min;
            }

        this.requestContext = requestContext;
        this.resource = resource;
        this.offerLimit = offerLimit;
        this.storageInterval = storageInterval;
        this.storageClass = resourceClass;
        this.minSize = min;
        this.maxSize = max;
        }

    @Override
    public OfferSetRequestParserContext getRequestContext()
        {
        return this.requestContext;
        }

    @Override
    public AbstractStorageReservationValidator.Result getResource()
        {
        return this.resource;
        }

    @Override
    public int getOfferLimit()
        {
        return this.offerLimit;
        }

    @Override
    public Interval getStorageInterval()
        {
        return this.storageInterval;
        }

    @Override
    public StorageClass getStorageClass()
        {
        return this.storageClass;
        }

    @Override
    public Long getMinSize()
        {
        return this.minSize;
        }

    @Override
    public Long getMaxSize()
        {
        return this.maxSize;
        }
    }
