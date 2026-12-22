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
 *     along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *   </meta:licence>
 * </meta:header>
 *
 * AIMetrics: [
 *     {
 *     "interval": "2026-12-22T06:24:04/2026-12-22T08:00:00",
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

package net.ivoa.calycopis.broker.engine.functional.metrics;

import java.util.UUID;

/**
 * One storage pool's allocated and reserved capacity for the measured block.
 *
 * The sizes use the allocation and reservation column units, which are GiB.
 * The Prometheus publisher converts them to bytes at the metric boundary.
 *
 * Available capacity is derived rather than stored, so there is one definition
 * of the relationship: allocated minus reserved.
 *
 */
public record StoragePoolMetricsRow(
    UUID poolUuid,
    String poolName,
    String storageClass,
    long allocatedSize,
    long reservedSize
    )
    {
    }
