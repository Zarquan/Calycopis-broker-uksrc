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
import net.ivoa.calycopis.cecrops.spring.model.CecropsAdminIdentity;
import net.ivoa.calycopis.cecrops.spring.model.CecropsComputeAllocation;
import net.ivoa.calycopis.cecrops.spring.model.CecropsComputeMemoryCeilingPolicy;
import net.ivoa.calycopis.cecrops.spring.model.CecropsComputeMemoryFloorPolicy;
import net.ivoa.calycopis.cecrops.spring.model.CecropsComputeOwnerPolicy;
import net.ivoa.calycopis.cecrops.spring.model.CecropsComputePolicy;
import net.ivoa.calycopis.cecrops.spring.model.CecropsComputePool;
import net.ivoa.calycopis.cecrops.spring.model.CecropsComputeTimeWindowPolicy;
import net.ivoa.calycopis.cecrops.spring.model.CecropsStorageAllocation;
import net.ivoa.calycopis.cecrops.spring.model.CecropsStorageOwnerPolicy;
import net.ivoa.calycopis.cecrops.spring.model.CecropsStoragePolicy;
import net.ivoa.calycopis.cecrops.spring.model.CecropsStoragePool;
import net.ivoa.calycopis.cecrops.spring.model.CecropsStorageSizeCeilingPolicy;
import net.ivoa.calycopis.cecrops.spring.model.CecropsStorageSizeFloorPolicy;
import net.ivoa.calycopis.cecrops.spring.model.CecropsStorageTimeWindowPolicy;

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
    public CecropsAdminIdentity identity(final IdentityEntity entity)
        {
        return new CecropsAdminIdentity(
            entity.getUuid(),
            entity.getUsername()
            );
        }

    /**
     * Map a compute pool entity.
     *
     */
    public CecropsComputePool computePool(final SimpleComputeResourcePoolEntity entity)
        {
        CecropsComputePool response = new CecropsComputePool(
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
    public CecropsStoragePool storagePool(final SimpleStorageResourcePoolEntity entity)
        {
        CecropsStoragePool response = new CecropsStoragePool(
            entity.getUuid(),
            entity.getName(),
            Integer.valueOf(
                entity.getPriority()
                ),
            Boolean.valueOf(
                entity.isEnabled()
                ),
            CecropsStoragePool.StorageClassEnum.valueOf(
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
    public CecropsComputeAllocation computeAllocation(final SimpleComputeAllocationEntity entity)
        {
        CecropsComputeAllocation response = new CecropsComputeAllocation(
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
    public CecropsStorageAllocation storageAllocation(final SimpleStorageAllocationEntity entity)
        {
        CecropsStorageAllocation response = new CecropsStorageAllocation(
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
    public CecropsComputePolicy computePolicy(final SimpleComputePoolPolicyEntity entity)
        {
        String kind = entity.getKind().getConfigName();
        switch (entity.getKind())
            {
            case MEMORY_FLOOR:
                return new CecropsComputeMemoryFloorPolicy(
                    entity.getMinimumMemory(),
                    entity.getUuid(),
                    entity.getPool().getUuid(),
                    kind,
                    entity.getName(),
                    entity.getCreated()
                    );
            case MEMORY_CEILING:
                return new CecropsComputeMemoryCeilingPolicy(
                    entity.getMaximumMemory(),
                    entity.getUuid(),
                    entity.getPool().getUuid(),
                    kind,
                    entity.getName(),
                    entity.getCreated()
                    );
            case OWNER:
                return new CecropsComputeOwnerPolicy(
                    entity.getUsername(),
                    entity.getUuid(),
                    entity.getPool().getUuid(),
                    kind,
                    entity.getName(),
                    entity.getCreated()
                    );
            case TIME_WINDOW:
                return new CecropsComputeTimeWindowPolicy(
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
    public CecropsStoragePolicy storagePolicy(final SimpleStoragePoolPolicyEntity entity)
        {
        String kind = entity.getKind().getConfigName();
        switch (entity.getKind())
            {
            case SIZE_FLOOR:
                return new CecropsStorageSizeFloorPolicy(
                    entity.getMinimumSize(),
                    entity.getUuid(),
                    entity.getPool().getUuid(),
                    kind,
                    entity.getName(),
                    entity.getCreated()
                    );
            case SIZE_CEILING:
                return new CecropsStorageSizeCeilingPolicy(
                    entity.getMaximumSize(),
                    entity.getUuid(),
                    entity.getPool().getUuid(),
                    kind,
                    entity.getName(),
                    entity.getCreated()
                    );
            case OWNER:
                return new CecropsStorageOwnerPolicy(
                    entity.getUsername(),
                    entity.getUuid(),
                    entity.getPool().getUuid(),
                    kind,
                    entity.getName(),
                    entity.getCreated()
                    );
            case TIME_WINDOW:
                return new CecropsStorageTimeWindowPolicy(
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
