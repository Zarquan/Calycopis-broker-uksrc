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
 *       "value": 4,
 *       "units": "%"
 *       }
 *     }
 *   ]
 *
 */

package net.ivoa.calycopis.broker.spring.webapp.admin;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntityFactory;
import net.ivoa.calycopis.broker.spring.webapp.error.BrokerProblemException;
import net.ivoa.calycopis.broker.spring.webapp.error.ProblemType;
import net.ivoa.calycopis.adminapi.spring.model.AdminStoragePoolCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminStoragePoolUpdate;

/**
 * Admin operations for storage pools.
 *
 */
@Slf4j
@Service
public class StoragePoolAdminService
    {

    private final SimpleStorageResourcePoolEntityFactory poolFactory;

    public StoragePoolAdminService(
        final SimpleStorageResourcePoolEntityFactory poolFactory
        ){
        this.poolFactory = poolFactory;
        }

    /**
     * Create a storage pool.
     *
     */
    public SimpleStorageResourcePoolEntity create(final AdminStoragePoolCreate request)
        {
        String name = request.getName();
        if (name == null || name.isBlank())
            {
            throw new BrokerProblemException(
                ProblemType.INVALID_STORAGE_POOL,
                "A storage pool needs a name."
                );
            }
        name = name.trim();
        if (this.poolFactory.findByName(name).isPresent())
            {
            throw new BrokerProblemException(
                ProblemType.STORAGE_POOL_NAME_IN_USE,
                "A storage pool named [" + name + "] already exists."
                );
            }

        StorageClass storageClass = StorageClass.DEFAULT;
        if (request.getStorageClass() != null)
            {
            storageClass = StorageClass.valueOf(
                request.getStorageClass().name()
                );
            }

        SimpleStorageResourcePoolEntity entity = this.poolFactory.create(
            name,
            request.getDescription(),
            storageClass
            );
        log.info(
            "Created storage pool [{}] [{}] with class [{}]",
            entity.getName(),
            entity.getUuid(),
            entity.getStorageClass()
            );
        return entity;
        }

    /**
     * List the storage pools.
     *
     */
    public List<SimpleStorageResourcePoolEntity> list()
        {
        return this.poolFactory.list();
        }

    /**
     * Select one storage pool.
     *
     */
    public SimpleStorageResourcePoolEntity select(final UUID identifier)
        {
        Optional<SimpleStorageResourcePoolEntity> entity = this.poolFactory.select(
            identifier
            );
        if (entity.isEmpty())
            {
            throw new BrokerProblemException(
                ProblemType.STORAGE_POOL_NOT_FOUND,
                "No storage pool with identifier [" + identifier + "]."
                );
            }
        return entity.get();
        }

    /**
     * Change a storage pool's offer settings.
     *
     */
    public SimpleStorageResourcePoolEntity update(
        final UUID identifier,
        final AdminStoragePoolUpdate request
        ){
        SimpleStorageResourcePoolEntity entity = this.select(
            identifier
            );
        if (request.getPriority() == null && request.getEnabled() == null)
            {
            throw new BrokerProblemException(
                ProblemType.INVALID_STORAGE_POOL,
                "A storage pool update needs a priority or an enabled flag."
                );
            }
        if (request.getPriority() != null && request.getPriority().intValue() < 0)
            {
            throw new BrokerProblemException(
                ProblemType.INVALID_STORAGE_POOL,
                "A storage pool priority cannot be negative."
                );
            }
        int priority = entity.getPriority();
        if (request.getPriority() != null)
            {
            priority = request.getPriority().intValue();
            }
        boolean enabled = entity.isEnabled();
        if (request.getEnabled() != null)
            {
            enabled = request.getEnabled().booleanValue();
            }
        entity = this.poolFactory.update(
            entity,
            priority,
            enabled
            );
        log.info(
            "Updated storage pool [{}] [{}] to priority [{}] and enabled [{}]",
            entity.getName(),
            entity.getUuid(),
            priority,
            enabled
            );
        return entity;
        }

    }
