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
 *     "interval": "2026-12-07T19:30:00/2026-12-07T20:00:00",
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

package net.ivoa.calycopis.broker.spring.pools;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Component;

import net.ivoa.calycopis.broker.engine.entities.storage.pool.AbstractStorageResourcePoolEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.policy.SimpleStoragePoolPolicyEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.policy.SimpleStoragePoolPolicyEntityFactory;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.policy.SimpleStoragePoolPolicyEntityRepository;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.policy.SimpleStoragePoolPolicyKind;

/**
 * The Spring-backed factory for storage pool policies.
 *
 */
@Component
public class SimpleStoragePoolPolicyEntityFactoryImpl
implements SimpleStoragePoolPolicyEntityFactory
    {
    private final SimpleStoragePoolPolicyEntityRepository repository;

    public SimpleStoragePoolPolicyEntityFactoryImpl(
        final SimpleStoragePoolPolicyEntityRepository repository
        ){
        this.repository = repository;
        }

    @Override
    public Optional<SimpleStoragePoolPolicyEntity> select(final UUID uuid)
        {
        return this.repository.findById(
            uuid
            );
        }

    @Override
    public List<SimpleStoragePoolPolicyEntity> list(
        final AbstractStorageResourcePoolEntity pool
        ){
        return this.repository.findByPoolOrderByCreatedAscUuidAsc(
            pool
            );
        }

    @Override
    public Optional<SimpleStoragePoolPolicyEntity> findByName(
        final AbstractStorageResourcePoolEntity pool,
        final String name
        ){
        return this.repository.findByPoolAndName(
            pool,
            name
            );
        }

    @Override
    public SimpleStoragePoolPolicyEntity create(
        final AbstractStorageResourcePoolEntity pool,
        final SimpleStoragePoolPolicyKind kind,
        final String name,
        final Long minimumSize,
        final Long maximumSize,
        final String username,
        final Integer startHour,
        final Integer endHour
        ){
        SimpleStoragePoolPolicyEntity entity = new SimpleStoragePoolPolicyEntity(
            pool,
            kind,
            name,
            minimumSize,
            maximumSize,
            username,
            startHour,
            endHour
            );
        return this.repository.save(
            entity
            );
        }

    @Override
    public SimpleStoragePoolPolicyEntity update(
        final SimpleStoragePoolPolicyEntity entity,
        final SimpleStoragePoolPolicyKind kind,
        final String name,
        final Long minimumSize,
        final Long maximumSize,
        final String username,
        final Integer startHour,
        final Integer endHour
        ){
        entity.update(
            kind,
            name,
            minimumSize,
            maximumSize,
            username,
            startHour,
            endHour
            );
        return this.repository.save(
            entity
            );
        }

    @Override
    public void delete(final SimpleStoragePoolPolicyEntity entity)
        {
        this.repository.delete(
            entity
            );
        }
    }
