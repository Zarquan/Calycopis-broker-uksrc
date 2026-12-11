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
 *     "interval": "2026-11-18T13:45:00/2026-11-18T17:00:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.0-rc.2",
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

package net.ivoa.calycopis.broker.engine.entities.compute.pool.policy;

import net.ivoa.calycopis.broker.engine.entities.pool.policy.ResourcePolicyResult;
import net.ivoa.calycopis.broker.engine.entities.pool.policy.ResourcePoolPolicy;
import net.ivoa.calycopis.broker.engine.functional.booking.compute.simple.SimpleComputeResourceCriteria;

/**
 * One acceptance rule owned by a compute pool.
 *
 * A policy sees the selection criteria and nothing else. It never sees the
 * query handler, so a policy cannot run a query or consume capacity.
 *
 */
public interface PoolPolicy
extends ResourcePoolPolicy<SimpleComputeResourceCriteria>
    {
    /**
     * The policy name used in diagnostics.
     *
     */
    public String getName();

    /**
     * Decide whether the request is this pool's business.
     *
     */
    public ResourcePolicyResult accepts(
        final SimpleComputeResourceCriteria criteria
        );
    }
