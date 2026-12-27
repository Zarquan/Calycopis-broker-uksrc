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
 *       "value": 10,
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
import net.ivoa.calycopis.broker.engine.entities.storage.pool.policy.SimpleStoragePoolPolicyEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.policy.SimpleStoragePoolPolicyEntityFactory;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.policy.SimpleStoragePoolPolicyKind;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.policy.SimpleStoragePoolPolicyValidation;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntityFactory;
import net.ivoa.calycopis.broker.spring.webapp.error.BrokerProblemException;
import net.ivoa.calycopis.broker.spring.webapp.error.ProblemType;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageOwnerPolicyCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageOwnerPolicyUpdate;
import net.ivoa.calycopis.adminapi.spring.model.AdminStoragePolicyCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageSizeCeilingPolicyCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageSizeCeilingPolicyUpdate;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageSizeFloorPolicyCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageSizeFloorPolicyUpdate;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageTimeWindowPolicyCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageTimeWindowPolicyUpdate;
import net.ivoa.calycopis.adminapi.spring.model.AdminUpdate;

/**
 * Admin operations for storage pool policies.
 *
 */
@Slf4j
@Service
public class StoragePolicyAdminService
    {

    private final SimpleStorageResourcePoolEntityFactory poolFactory;

    private final SimpleStoragePoolPolicyEntityFactory policyFactory;

    public StoragePolicyAdminService(
        final SimpleStorageResourcePoolEntityFactory poolFactory,
        final SimpleStoragePoolPolicyEntityFactory policyFactory
        ){
        this.poolFactory = poolFactory;
        this.policyFactory = policyFactory;
        }

    /**
     * List the policies of one pool.
     *
     */
    public List<SimpleStoragePoolPolicyEntity> list(final UUID poolIdentifier)
        {
        SimpleStorageResourcePoolEntity pool = this.findPool(
            poolIdentifier
            );
        return this.policyFactory.list(
            pool
            );
        }

    /**
     * Add a policy to one pool.
     *
     */
    public SimpleStoragePoolPolicyEntity create(
        final UUID poolIdentifier,
        final AdminStoragePolicyCreate request
        ){
        SimpleStorageResourcePoolEntity pool = this.findPool(
            poolIdentifier
            );
        PolicyValues policy = this.values(
            request
            );
        if (this.policyFactory.findByName(pool, policy.name()).isPresent())
            {
            throw new BrokerProblemException(
                ProblemType.STORAGE_POLICY_NAME_IN_USE,
                "A policy named [" + policy.name() + "] already exists in this pool."
                );
            }
        SimpleStoragePoolPolicyEntity entity = this.policyFactory.create(
            pool,
            policy.kind(),
            policy.name(),
            policy.minimumSize(),
            policy.maximumSize(),
            policy.username(),
            policy.startHour(),
            policy.endHour()
            );
        log.info(
            "Created storage policy [{}] [{}] for pool [{}]",
            entity.getName(),
            entity.getUuid(),
            pool.getName()
            );
        return entity;
        }

    /**
     * Select one policy.
     *
     */
    public SimpleStoragePoolPolicyEntity select(final UUID identifier)
        {
        return this.find(
            identifier
            );
        }

    /**
     * Change one policy.
     *
     */
    public SimpleStoragePoolPolicyEntity update(
        final UUID identifier,
        final AdminUpdate request
        ){
        SimpleStoragePoolPolicyEntity entity = this.find(
            identifier
            );
        PolicyValues policy = this.values(
            request
            );
        Optional<SimpleStoragePoolPolicyEntity> named = this.policyFactory.findByName(
            entity.getPool(),
            policy.name()
            );
        if (named.isPresent() && !named.get().getUuid().equals(entity.getUuid()))
            {
            throw new BrokerProblemException(
                ProblemType.STORAGE_POLICY_NAME_IN_USE,
                "A policy named [" + policy.name() + "] already exists in this pool."
                );
            }
        entity = this.policyFactory.update(
            entity,
            policy.kind(),
            policy.name(),
            policy.minimumSize(),
            policy.maximumSize(),
            policy.username(),
            policy.startHour(),
            policy.endHour()
            );
        log.info(
            "Updated storage policy [{}] [{}]",
            entity.getName(),
            entity.getUuid()
            );
        return entity;
        }

    /**
     * Delete one policy.
     *
     */
    public void delete(final UUID identifier)
        {
        SimpleStoragePoolPolicyEntity entity = this.find(
            identifier
            );
        this.policyFactory.delete(
            entity
            );
        log.info(
            "Deleted storage policy [{}] [{}]",
            entity.getName(),
            entity.getUuid()
            );
        }

    /**
     * Resolve the pool named in the path.
     *
     */
    private SimpleStorageResourcePoolEntity findPool(final UUID identifier)
        {
        Optional<SimpleStorageResourcePoolEntity> selected = this.poolFactory.select(
            identifier
            );
        if (selected.isEmpty())
            {
            throw new BrokerProblemException(
                ProblemType.STORAGE_POOL_NOT_FOUND,
                "No storage pool with identifier [" + identifier + "]."
                );
            }
        return selected.get();
        }

    /**
     * Resolve the policy named in the path.
     *
     */
    private SimpleStoragePoolPolicyEntity find(final UUID identifier)
        {
        Optional<SimpleStoragePoolPolicyEntity> selected = this.policyFactory.select(
            identifier
            );
        if (selected.isEmpty())
            {
            throw new BrokerProblemException(
                ProblemType.STORAGE_POLICY_NOT_FOUND,
                "No storage policy with identifier [" + identifier + "]."
                );
            }
        return selected.get();
        }

    /**
     * Extract and validate a policy create request.
     *
     */
    private PolicyValues values(final AdminStoragePolicyCreate request)
        {
        if (request instanceof AdminStorageSizeFloorPolicyCreate floor)
            {
            return validate(
                SimpleStoragePoolPolicyKind.SIZE_FLOOR,
                request.getName(),
                floor.getMinimumSize(),
                null,
                null,
                null,
                null
                );
            }
        if (request instanceof AdminStorageSizeCeilingPolicyCreate ceiling)
            {
            return validate(
                SimpleStoragePoolPolicyKind.SIZE_CEILING,
                request.getName(),
                null,
                ceiling.getMaximumSize(),
                null,
                null,
                null
                );
            }
        if (request instanceof AdminStorageOwnerPolicyCreate owner)
            {
            return validate(
                SimpleStoragePoolPolicyKind.OWNER,
                request.getName(),
                null,
                null,
                owner.getUsername(),
                null,
                null
                );
            }
        if (request instanceof AdminStorageTimeWindowPolicyCreate window)
            {
            return validate(
                SimpleStoragePoolPolicyKind.TIME_WINDOW,
                request.getName(),
                null,
                null,
                null,
                window.getStartHour(),
                window.getEndHour()
                );
            }
        throw new BrokerProblemException(
            ProblemType.INVALID_STORAGE_POLICY,
            "Unknown storage pool policy kind [" + request.getKind() + "]."
            );
        }

    /**
     * Extract and validate a policy update request.
     *
     */
    private PolicyValues values(final AdminUpdate request)
        {
        if (request instanceof AdminStorageSizeFloorPolicyUpdate floor)
            {
            return validate(
                SimpleStoragePoolPolicyKind.SIZE_FLOOR,
                floor.getName(),
                floor.getMinimumSize(),
                null,
                null,
                null,
                null
                );
            }
        if (request instanceof AdminStorageSizeCeilingPolicyUpdate ceiling)
            {
            return validate(
                SimpleStoragePoolPolicyKind.SIZE_CEILING,
                ceiling.getName(),
                null,
                ceiling.getMaximumSize(),
                null,
                null,
                null
                );
            }
        if (request instanceof AdminStorageOwnerPolicyUpdate owner)
            {
            return validate(
                SimpleStoragePoolPolicyKind.OWNER,
                owner.getName(),
                null,
                null,
                owner.getUsername(),
                null,
                null
                );
            }
        if (request instanceof AdminStorageTimeWindowPolicyUpdate window)
            {
            return validate(
                SimpleStoragePoolPolicyKind.TIME_WINDOW,
                window.getName(),
                null,
                null,
                null,
                window.getStartHour(),
                window.getEndHour()
                );
            }
        throw new BrokerProblemException(
            ProblemType.INVALID_STORAGE_POLICY,
            "The update command is not a storage pool policy update."
            );
        }

    /**
     * Validate and trim the fields of a policy request.
     *
     */
    private static PolicyValues validate(
        final SimpleStoragePoolPolicyKind kind,
        final String name,
        final Long minimumSize,
        final Long maximumSize,
        final String username,
        final Integer startHour,
        final Integer endHour
        ){
        Optional<String> error = SimpleStoragePoolPolicyValidation.validate(
            kind.getConfigName(),
            name,
            minimumSize,
            maximumSize,
            username,
            startHour,
            endHour
            );
        if (error.isPresent())
            {
            throw new BrokerProblemException(
                ProblemType.INVALID_STORAGE_POLICY,
                error.get()
                );
            }
        return new PolicyValues(
            kind,
            name.trim(),
            minimumSize,
            maximumSize,
            username,
            startHour,
            endHour
            );
        }

    /**
     * A validated policy request.
     *
     */
    private record PolicyValues(
        SimpleStoragePoolPolicyKind kind,
        String name,
        Long minimumSize,
        Long maximumSize,
        String username,
        Integer startHour,
        Integer endHour
        )
        {
        }

    }
