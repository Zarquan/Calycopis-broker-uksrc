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

package net.ivoa.calycopis.broker.spring.webapp;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;

/**
 * Tests that the admin response records keep the shared field shape.
 *
 */
public class PoolAdminShapeTest
    {

    @Test
    public void testPoolResponsesKeepTheirFields()
        {
        UUID uuid = UUID.randomUUID();
        Instant created = Instant.now();
        PoolResponseFields compute = new ComputePoolResponse(
            uuid,
            "compute",
            "description",
            3,
            true,
            created
            );
        PoolResponseFields storage = new StoragePoolResponse(
            uuid,
            "storage",
            "description",
            3,
            true,
            StorageClass.VOLUME,
            created
            );

        Assertions.assertEquals(
            uuid,
            compute.uuid()
            );
        Assertions.assertEquals(
            3,
            storage.priority()
            );
        Assertions.assertTrue(
            storage.enabled()
            );
        }

    @Test
    public void testAllocationResponsesKeepTheirFields()
        {
        UUID uuid = UUID.randomUUID();
        UUID pool = UUID.randomUUID();
        Instant start = Instant.now();
        AllocationResponseFields compute = new ComputeAllocationResponse(
            uuid,
            pool,
            2L,
            4L,
            start,
            null,
            start
            );
        AllocationResponseFields storage = new StorageAllocationResponse(
            uuid,
            pool,
            8L,
            start,
            null,
            start
            );

        Assertions.assertEquals(
            pool,
            compute.pool()
            );
        Assertions.assertEquals(
            8L,
            ((StorageAllocationResponse) storage).size()
            );
        }
    }
