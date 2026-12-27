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
 *     "timestamp": "2026-12-24T06:56:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.2-rc.5",
 *     "model": "deepseek-flash",
 *     "contribution": {
 *       "value": 100,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-12-27T06:45:13/2026-12-27T07:14:23",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.2-rc.5",
 *     "model": "deepseek-flash",
 *     "contribution": {
 *       "value": 12,
 *       "units": "%"
 *       }
 *     }
 *   ]
 *
 */

package net.ivoa.calycopis.broker.spring.webapp.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import net.ivoa.calycopis.broker.engine.entities.compute.allocation.simple.SimpleComputeAllocationEntity;
import net.ivoa.calycopis.broker.engine.entities.compute.pool.AbstractComputeResourcePoolEntity;
import net.ivoa.calycopis.broker.engine.entities.compute.pool.policy.SimpleComputePoolPolicyEntity;
import net.ivoa.calycopis.broker.engine.entities.compute.pool.policy.SimpleComputePoolPolicyKind;
import net.ivoa.calycopis.broker.engine.entities.compute.pool.simple.SimpleComputeResourcePoolEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.allocation.simple.SimpleStorageAllocationEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.AbstractStorageResourcePoolEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.policy.SimpleStoragePoolPolicyEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.policy.SimpleStoragePoolPolicyKind;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntity;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeAllocation;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeMemoryFloorPolicy;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputePool;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageAllocation;
import net.ivoa.calycopis.adminapi.spring.model.AdminStoragePool;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageSizeFloorPolicy;

/**
 * Tests the entity-to-generated-model mapping for the admin responses.
 *
 */
public class AdminResponseMapperTest
    {

    @Test
    public void computePoolFieldsArePreserved()
        {
        SimpleComputeResourcePoolEntity entity = Mockito.mock(
            SimpleComputeResourcePoolEntity.class
            );
        UUID identifier = UUID.randomUUID();
        Instant created = Instant.now();
        Mockito.when(entity.getUuid()).thenReturn(identifier);
        Mockito.when(entity.getName()).thenReturn("compute");
        Mockito.when(entity.getDescription()).thenReturn("description");
        Mockito.when(entity.getPriority()).thenReturn(3);
        Mockito.when(entity.isEnabled()).thenReturn(true);
        Mockito.when(entity.getCreated()).thenReturn(created);

        AdminComputePool response = new AdminResponseMapper().computePool(
            entity
            );

        assertEquals(identifier, response.getUuid());
        assertEquals("compute", response.getName());
        assertEquals("description", response.getDescription());
        assertEquals(Integer.valueOf(3), response.getPriority());
        assertEquals(Boolean.TRUE, response.getEnabled());
        assertEquals(created, response.getCreated());
        }

    @Test
    public void storagePoolFieldsArePreserved()
        {
        SimpleStorageResourcePoolEntity entity = Mockito.mock(
            SimpleStorageResourcePoolEntity.class
            );
        UUID identifier = UUID.randomUUID();
        Instant created = Instant.now();
        Mockito.when(entity.getUuid()).thenReturn(identifier);
        Mockito.when(entity.getName()).thenReturn("storage");
        Mockito.when(entity.getDescription()).thenReturn("description");
        Mockito.when(entity.getPriority()).thenReturn(3);
        Mockito.when(entity.isEnabled()).thenReturn(true);
        Mockito.when(entity.getStorageClass()).thenReturn(StorageClass.VOLUME);
        Mockito.when(entity.getCreated()).thenReturn(created);

        AdminStoragePool response = new AdminResponseMapper().storagePool(
            entity
            );

        assertEquals(identifier, response.getUuid());
        assertEquals("storage", response.getName());
        assertEquals(AdminStoragePool.StorageClassEnum.VOLUME, response.getStorageClass());
        assertEquals(Integer.valueOf(3), response.getPriority());
        assertEquals(Boolean.TRUE, response.getEnabled());
        }

    @Test
    public void computeAllocationFieldsArePreserved()
        {
        SimpleComputeAllocationEntity entity = Mockito.mock(
            SimpleComputeAllocationEntity.class
            );
        AbstractComputeResourcePoolEntity pool = Mockito.mock(
            AbstractComputeResourcePoolEntity.class
            );
        UUID identifier = UUID.randomUUID();
        UUID poolIdentifier = UUID.randomUUID();
        Instant start = Instant.now();
        Mockito.when(entity.getUuid()).thenReturn(identifier);
        Mockito.when(entity.getPool()).thenReturn(pool);
        Mockito.when(pool.getUuid()).thenReturn(poolIdentifier);
        Mockito.when(entity.getCores()).thenReturn(2L);
        Mockito.when(entity.getMemory()).thenReturn(4L);
        Mockito.when(entity.getStart()).thenReturn(start);
        Mockito.when(entity.getEnd()).thenReturn(null);
        Mockito.when(entity.getCreated()).thenReturn(start);

        AdminComputeAllocation response = new AdminResponseMapper().computeAllocation(
            entity
            );

        assertEquals(identifier, response.getUuid());
        assertEquals(poolIdentifier, response.getPool());
        assertEquals(Long.valueOf(2L), response.getCores());
        assertEquals(Long.valueOf(4L), response.getMemory());
        assertEquals(start, response.getStart());
        assertNull(response.getEnd());
        }

    @Test
    public void storageAllocationFieldsArePreserved()
        {
        SimpleStorageAllocationEntity entity = Mockito.mock(
            SimpleStorageAllocationEntity.class
            );
        AbstractStorageResourcePoolEntity pool = Mockito.mock(
            AbstractStorageResourcePoolEntity.class
            );
        UUID identifier = UUID.randomUUID();
        UUID poolIdentifier = UUID.randomUUID();
        Instant start = Instant.now();
        Mockito.when(entity.getUuid()).thenReturn(identifier);
        Mockito.when(entity.getPool()).thenReturn(pool);
        Mockito.when(pool.getUuid()).thenReturn(poolIdentifier);
        Mockito.when(entity.getSize()).thenReturn(8L);
        Mockito.when(entity.getStart()).thenReturn(start);
        Mockito.when(entity.getEnd()).thenReturn(null);
        Mockito.when(entity.getCreated()).thenReturn(start);

        AdminStorageAllocation response = new AdminResponseMapper().storageAllocation(
            entity
            );

        assertEquals(identifier, response.getUuid());
        assertEquals(poolIdentifier, response.getPool());
        assertEquals(Long.valueOf(8L), response.getSize());
        assertEquals(start, response.getStart());
        assertNull(response.getEnd());
        }

    @Test
    public void computePolicyMapsToItsConcreteType()
        {
        SimpleComputePoolPolicyEntity entity = Mockito.mock(
            SimpleComputePoolPolicyEntity.class
            );
        AbstractComputeResourcePoolEntity pool = Mockito.mock(
            AbstractComputeResourcePoolEntity.class
            );
        UUID identifier = UUID.randomUUID();
        UUID poolIdentifier = UUID.randomUUID();
        Instant created = Instant.now();
        Mockito.when(entity.getKind()).thenReturn(SimpleComputePoolPolicyKind.MEMORY_FLOOR);
        Mockito.when(entity.getMinimumMemory()).thenReturn(4L);
        Mockito.when(entity.getUuid()).thenReturn(identifier);
        Mockito.when(entity.getPool()).thenReturn(pool);
        Mockito.when(pool.getUuid()).thenReturn(poolIdentifier);
        Mockito.when(entity.getName()).thenReturn("floor");
        Mockito.when(entity.getCreated()).thenReturn(created);

        Object response = new AdminResponseMapper().computePolicy(
            entity
            );

        AdminComputeMemoryFloorPolicy policy = assertInstanceOf(
            AdminComputeMemoryFloorPolicy.class,
            response
            );
        assertEquals(SimpleComputePoolPolicyKind.MEMORY_FLOOR.getConfigName(), policy.getKind());
        assertEquals(Long.valueOf(4L), policy.getMinimumMemory());
        assertEquals("floor", policy.getName());
        }

    @Test
    public void storagePolicyMapsToItsConcreteType()
        {
        SimpleStoragePoolPolicyEntity entity = Mockito.mock(
            SimpleStoragePoolPolicyEntity.class
            );
        AbstractStorageResourcePoolEntity pool = Mockito.mock(
            AbstractStorageResourcePoolEntity.class
            );
        UUID identifier = UUID.randomUUID();
        UUID poolIdentifier = UUID.randomUUID();
        Instant created = Instant.now();
        Mockito.when(entity.getKind()).thenReturn(SimpleStoragePoolPolicyKind.SIZE_FLOOR);
        Mockito.when(entity.getMinimumSize()).thenReturn(8L);
        Mockito.when(entity.getUuid()).thenReturn(identifier);
        Mockito.when(entity.getPool()).thenReturn(pool);
        Mockito.when(pool.getUuid()).thenReturn(poolIdentifier);
        Mockito.when(entity.getName()).thenReturn("floor");
        Mockito.when(entity.getCreated()).thenReturn(created);

        Object response = new AdminResponseMapper().storagePolicy(
            entity
            );

        AdminStorageSizeFloorPolicy policy = assertInstanceOf(
            AdminStorageSizeFloorPolicy.class,
            response
            );
        assertEquals(SimpleStoragePoolPolicyKind.SIZE_FLOOR.getConfigName(), policy.getKind());
        assertEquals(Long.valueOf(8L), policy.getMinimumSize());
        assertEquals("floor", policy.getName());
        }

    }
