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
 *     "timestamp": "2026-11-28T03:00:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.0-rc.2",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 100,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-12-07T19:30:00/2026-12-07T20:00:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.2-rc.5",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 10,
 *       "units": "%"
 *       }
 *     }
 *   ]
 *
 */

package net.ivoa.calycopis.broker.engine.entities.storage.pool.simple;

import java.util.List;
import java.util.Optional;

import net.ivoa.calycopis.broker.engine.entities.component.AbstractEntityRepository;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;

/**
 * The persistence interface for storage pools, free of Spring.
 *
 * It follows the same split as the compute pool and identity repositories: the
 * engine declares what it needs, and spring/jpa/ supplies the Spring Data
 * implementation.
 *
 */
public interface SimpleStorageResourcePoolEntityRepository
extends AbstractEntityRepository<SimpleStorageResourcePoolEntity>
    {
    /**
     * Find a pool by its name.
     *
     */
    public Optional<SimpleStorageResourcePoolEntity> findByName(final String name);

    /**
     * List every pool.
     *
     */
    public List<SimpleStorageResourcePoolEntity> findAll();

    /**
     * List enabled pools of one class in offer order.
     *
     */
    public List<SimpleStorageResourcePoolEntity> findByEnabledTrueAndStorageClassOrderByPriorityAscNameAscUuidAsc(
        final StorageClass storageClass
        );

    }
