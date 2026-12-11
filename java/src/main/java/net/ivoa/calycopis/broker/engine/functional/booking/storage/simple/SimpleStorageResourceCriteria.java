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
 *     },
 *     {
 *     "interval": "2026-12-11T13:00:00/2026-12-11T18:00:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.2-rc.5",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 10,
 *       "units": "%"
 *       }
 *     }]
 *
 */

package net.ivoa.calycopis.broker.engine.functional.booking.storage.simple;

import org.threeten.extra.Interval;

import net.ivoa.calycopis.broker.engine.entities.identity.IdentityEntity;
import net.ivoa.calycopis.broker.engine.entities.offerset.OfferSetRequestParserContext;
import net.ivoa.calycopis.broker.engine.entities.pool.policy.ResourceCriteria;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationValidator;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;

/**
 * The selection criteria for a storage pool booking.
 *
 * The criteria describe one validated storage result being bid for: the parsed
 * request context, the storage result, the offer limit, the exact storage
 * interval the reservation will hold, the requested sizes and the storage class
 * the pool must serve.
 *
 * They carry no query handler, so a stage 7 pool policy can inspect the
 * selection without seeing the functional engine that runs the query.
 *
 */
public interface SimpleStorageResourceCriteria
extends ResourceCriteria
    {

    /**
     * Get the parsed request context.
     *
     */
    public OfferSetRequestParserContext getRequestContext();

    /**
     * Get the storage resource being bid for.
     *
     */
    public AbstractStorageReservationValidator.Result getResource();

    /**
     * Get the maximum number of offers the pool may return.
     *
     */
    public int getOfferLimit();

    /**
     * Get the exact interval the storage reservation will hold.
     *
     * The interval includes storage preparation, its available window and its
     * release window. It is derived by the caller from the compute candidate
     * and the data resources, and is not searched by the query.
     *
     */
    public Interval getStorageInterval();

    /**
     * Get the storage class this result was validated for.
     *
     */
    public StorageClass getStorageClass();

    /**
     * Get the minimum requested storage size, in GiB.
     *
     */
    public Long getMinSize();

    /**
     * Get the maximum requested storage size, in GiB.
     *
     */
    public Long getMaxSize();

    /**
     * Get the owner identity for policies that route on owner.
     *
     */
    default IdentityEntity getOwner()
        {
        return getRequestContext().getOwner();
        }

    /**
     * Get the requested start interval for policies that route on time.
     *
     */
    default Interval getStartInterval()
        {
        return getRequestContext().getStartInterval();
        }
    }
