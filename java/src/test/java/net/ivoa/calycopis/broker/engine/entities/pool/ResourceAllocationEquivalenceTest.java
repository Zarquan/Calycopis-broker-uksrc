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
 *     along with this software.  If not, see <http://www.gnu.org/licenses/>.
 *   </meta:licence>
 * </meta:header>
 *
 * AIMetrics: [
 *     {
 *     "interval": "2026-12-11T13:00:00/2026-12-11T18:00:00",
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

package net.ivoa.calycopis.broker.engine.entities.pool;

import java.time.Instant;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import net.ivoa.calycopis.broker.engine.entities.compute.allocation.simple.SimpleComputeAllocationEntity;
import net.ivoa.calycopis.broker.engine.entities.compute.pool.simple.SimpleComputeResourcePoolEntity;
import net.ivoa.calycopis.broker.engine.entities.pool.allocation.AbstractResourceAllocation;
import net.ivoa.calycopis.broker.engine.entities.storage.allocation.simple.SimpleStorageAllocationEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntity;

/**
 * Tests that compute and storage allocations expose the shared window.
 *
 */
public class ResourceAllocationEquivalenceTest
    {

    @Test
    public void testComputeAndStorageAllocationsShareWindow()
        {
        Instant start = Instant.ofEpochSecond(1000L);
        Instant end = Instant.ofEpochSecond(2000L);
        SimpleComputeResourcePoolEntity computePool = new SimpleComputeResourcePoolEntity(
            "compute",
            "compute pool"
            );
        SimpleStorageResourcePoolEntity storagePool = new SimpleStorageResourcePoolEntity(
            "storage",
            "storage pool",
            StorageClass.VOLUME
            );

        SimpleComputeAllocationEntity compute = new SimpleComputeAllocationEntity(
            computePool,
            2L,
            4L,
            start,
            end
            );
        SimpleStorageAllocationEntity storage = new SimpleStorageAllocationEntity(
            storagePool,
            8L,
            start,
            end
            );

        Assertions.assertTrue(
            compute instanceof AbstractResourceAllocation
            );
        Assertions.assertTrue(
            storage instanceof AbstractResourceAllocation
            );
        Assertions.assertEquals(
            start,
            compute.getStart()
            );
        Assertions.assertEquals(
            end,
            compute.getEnd()
            );
        Assertions.assertEquals(
            start,
            storage.getStart()
            );
        Assertions.assertEquals(
            end,
            storage.getEnd()
            );
        Assertions.assertEquals(
            2L,
            compute.getCores()
            );
        Assertions.assertEquals(
            8L,
            storage.getSize()
            );
        }
    }
