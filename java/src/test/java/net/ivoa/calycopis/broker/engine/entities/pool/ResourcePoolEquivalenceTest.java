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

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import net.ivoa.calycopis.broker.engine.entities.compute.pool.simple.SimpleComputeResourcePoolEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntity;

/**
 * Tests that compute and storage pools expose the shared pool shape.
 *
 */
public class ResourcePoolEquivalenceTest
    {

    @Test
    public void testComputeAndStoragePoolsSharePriorityAndEnabled()
        {
        SimpleComputeResourcePoolEntity compute = new SimpleComputeResourcePoolEntity(
            "compute",
            "compute pool",
            7,
            false
            );
        SimpleStorageResourcePoolEntity storage = new SimpleStorageResourcePoolEntity(
            "storage",
            "storage pool",
            7,
            false,
            StorageClass.VOLUME
            );

        Assertions.assertTrue(
            compute instanceof AbstractResourcePool
            );
        Assertions.assertTrue(
            storage instanceof AbstractResourcePool
            );
        Assertions.assertEquals(
            7,
            compute.getPriority()
            );
        Assertions.assertEquals(
            7,
            storage.getPriority()
            );
        Assertions.assertFalse(
            compute.isEnabled()
            );
        Assertions.assertFalse(
            storage.isEnabled()
            );
        Assertions.assertEquals(
            StorageClass.VOLUME,
            storage.getStorageClass()
            );
        }
    }
