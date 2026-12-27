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
 *       "value": 25,
 *       "units": "%"
 *       }
 *     }
 *   ]
 *
 */

package net.ivoa.calycopis.broker.spring.webapp.admin;

import org.springframework.stereotype.Component;

import net.ivoa.calycopis.broker.engine.entities.compute.allocation.simple.SimpleComputeAllocationEntity;
import net.ivoa.calycopis.broker.engine.entities.compute.pool.policy.SimpleComputePoolPolicyEntity;
import net.ivoa.calycopis.broker.engine.entities.compute.pool.simple.SimpleComputeResourcePoolEntity;
import net.ivoa.calycopis.broker.engine.entities.identity.IdentityEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.allocation.simple.SimpleStorageAllocationEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.policy.SimpleStoragePoolPolicyEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntity;
import net.ivoa.calycopis.adminapi.spring.model.AdminIdentity;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeAllocation;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeMemoryCeilingPolicy;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeMemoryFloorPolicy;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeOwnerPolicy;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputePolicy;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputePool;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeTimeWindowPolicy;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageAllocation;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageOwnerPolicy;
import net.ivoa.calycopis.adminapi.spring.model.AdminStoragePolicy;
import net.ivoa.calycopis.adminapi.spring.model.AdminStoragePool;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageSizeCeilingPolicy;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageSizeFloorPolicy;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageTimeWindowPolicy;

/**
 * Maps broker entities onto the generated admin response models.
 *
 */
@Component
public class AdminResponseMapper
    {

    /**
     * Map an identity entity.
     *
     */
    public AdminIdentity identity(final IdentityEntity entity)
        {
        return new AdminIdentity(
            entity.getUuid(),
            entity.getUsername()
            );
        }

    /**
     * Map a compute pool entity.
     *
     */
    public AdminComputePool computePool(final SimpleComputeResourcePoolEntity entity)
        {
        AdminComputePool response = new AdminComputePool(
            entity.getUuid(),
            entity.getName(),
            Integer.valueOf(
                entity.getPriority()
                ),
            Boolean.valueOf(
                entity.isEnabled()
                ),
            entity.getCreated()
            );
        response.setDescription(
            entity.getDescription()
            );
        return response;
        }

    /**
     * Map a storage pool entity.
     *
     */
    public AdminStoragePool storagePool(final SimpleStorageResourcePoolEntity entity)
        {
        AdminStoragePool response = new AdminStoragePool(
            entity.getUuid(),
            entity.getName(),
            Integer.valueOf(
                entity.getPriority()
                ),
            Boolean.valueOf(
                entity.isEnabled()
                ),
            AdminStoragePool.StorageClassEnum.valueOf(
                entity.getStorageClass().name()
                ),
            entity.getCreated()
            );
        response.setDescription(
            entity.getDescription()
            );
        return response;
        }

    /**
     * Map a compute allocation entity.
     *
     */
    public AdminComputeAllocation computeAllocation(final SimpleComputeAllocationEntity entity)
        {
        AdminComputeAllocation response = new AdminComputeAllocation(
            entity.getUuid(),
            entity.getPool().getUuid(),
            Long.valueOf(
                entity.getCores()
                ),
            Long.valueOf(
                entity.getMemory()
                ),
            entity.getStart(),
            entity.getCreated()
            );
        response.setEnd(
            entity.getEnd()
            );
        return response;
        }

    /**
     * Map a storage allocation entity.
     *
     */
    public AdminStorageAllocation storageAllocation(final SimpleStorageAllocationEntity entity)
        {
        AdminStorageAllocation response = new AdminStorageAllocation(
            entity.getUuid(),
            entity.getPool().getUuid(),
            Long.valueOf(
                entity.getSize()
                ),
            entity.getStart(),
            entity.getCreated()
            );
        response.setEnd(
            entity.getEnd()
            );
        return response;
        }

    /**
     * Map a compute policy entity onto its concrete kind.
     *
     */
    public AdminComputePolicy computePolicy(final SimpleComputePoolPolicyEntity entity)
        {
        String kind = entity.getKind().getConfigName();
        switch (entity.getKind())
            {
            case MEMORY_FLOOR:
                return new AdminComputeMemoryFloorPolicy(
                    entity.getMinimumMemory(),
                    entity.getUuid(),
                    entity.getPool().getUuid(),
                    kind,
                    entity.getName(),
                    entity.getCreated()
                    );
            case MEMORY_CEILING:
                return new AdminComputeMemoryCeilingPolicy(
                    entity.getMaximumMemory(),
                    entity.getUuid(),
                    entity.getPool().getUuid(),
                    kind,
                    entity.getName(),
                    entity.getCreated()
                    );
            case OWNER:
                return new AdminComputeOwnerPolicy(
                    entity.getUsername(),
                    entity.getUuid(),
                    entity.getPool().getUuid(),
                    kind,
                    entity.getName(),
                    entity.getCreated()
                    );
            case TIME_WINDOW:
                return new AdminComputeTimeWindowPolicy(
                    entity.getStartHour(),
                    entity.getEndHour(),
                    entity.getUuid(),
                    entity.getPool().getUuid(),
                    kind,
                    entity.getName(),
                    entity.getCreated()
                    );
            default:
                throw new IllegalStateException(
                    "Unknown compute pool policy kind [" + entity.getKind() + "]."
                    );
            }
        }

    /**
     * Map a storage policy entity onto its concrete kind.
     *
     */
    public AdminStoragePolicy storagePolicy(final SimpleStoragePoolPolicyEntity entity)
        {
        String kind = entity.getKind().getConfigName();
        switch (entity.getKind())
            {
            case SIZE_FLOOR:
                return new AdminStorageSizeFloorPolicy(
                    entity.getMinimumSize(),
                    entity.getUuid(),
                    entity.getPool().getUuid(),
                    kind,
                    entity.getName(),
                    entity.getCreated()
                    );
            case SIZE_CEILING:
                return new AdminStorageSizeCeilingPolicy(
                    entity.getMaximumSize(),
                    entity.getUuid(),
                    entity.getPool().getUuid(),
                    kind,
                    entity.getName(),
                    entity.getCreated()
                    );
            case OWNER:
                return new AdminStorageOwnerPolicy(
                    entity.getUsername(),
                    entity.getUuid(),
                    entity.getPool().getUuid(),
                    kind,
                    entity.getName(),
                    entity.getCreated()
                    );
            case TIME_WINDOW:
                return new AdminStorageTimeWindowPolicy(
                    entity.getStartHour(),
                    entity.getEndHour(),
                    entity.getUuid(),
                    entity.getPool().getUuid(),
                    kind,
                    entity.getName(),
                    entity.getCreated()
                    );
            default:
                throw new IllegalStateException(
                    "Unknown storage pool policy kind [" + entity.getKind() + "]."
                    );
            }
        }

    }
