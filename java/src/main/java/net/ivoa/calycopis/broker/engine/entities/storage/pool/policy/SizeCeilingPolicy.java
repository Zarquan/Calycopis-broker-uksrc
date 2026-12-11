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
 *     "interval": "2026-12-07T19:30:00/2026-12-07T20:00:00",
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

package net.ivoa.calycopis.broker.engine.entities.storage.pool.policy;

import net.ivoa.calycopis.broker.engine.entities.pool.policy.ResourcePolicyResult;
import net.ivoa.calycopis.broker.engine.entities.pool.policy.ResourcePolicyResultBean;
import net.ivoa.calycopis.broker.engine.functional.booking.storage.simple.SimpleStorageResourceCriteria;

/**
 * Accepts requests whose maximum requested size is at most a ceiling.
 *
 */
public class SizeCeilingPolicy
implements StoragePoolPolicy
    {
    public static final String REASON_TYPE = "urn:storage-policy-size-ceiling";

    private final String name;
    private final long maximumSize;

    public SizeCeilingPolicy(
        final String name,
        final long maximumSize
        ){
        this.name = name;
        this.maximumSize = maximumSize;
        }

    @Override
    public String getName()
        {
        return this.name;
        }

    @Override
    public ResourcePolicyResult accepts(final SimpleStorageResourceCriteria criteria)
        {
        if (criteria == null)
            {
            return StoragePoolPolicyMessages.decline(
                REASON_TYPE,
                "No request criteria were supplied."
                );
            }
        Long maximum = criteria.getMaxSize();
        if (maximum == null)
            {
            return StoragePoolPolicyMessages.decline(
                REASON_TYPE,
                "The request has no maximum storage size."
                );
            }
        if (maximum.longValue() > this.maximumSize)
            {
            return StoragePoolPolicyMessages.decline(
                REASON_TYPE,
                "Request maximum size [" + maximum + "] GiB is above the ["
                    + this.maximumSize + "] GiB ceiling."
                );
            }
        return ResourcePolicyResultBean.accepted();
        }
    }
