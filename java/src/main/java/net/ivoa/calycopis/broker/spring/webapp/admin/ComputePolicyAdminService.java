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
import net.ivoa.calycopis.broker.engine.entities.compute.pool.policy.SimpleComputePoolPolicyEntity;
import net.ivoa.calycopis.broker.engine.entities.compute.pool.policy.SimpleComputePoolPolicyEntityFactory;
import net.ivoa.calycopis.broker.engine.entities.compute.pool.policy.SimpleComputePoolPolicyKind;
import net.ivoa.calycopis.broker.engine.entities.compute.pool.policy.SimpleComputePoolPolicyValidation;
import net.ivoa.calycopis.broker.engine.entities.compute.pool.simple.SimpleComputeResourcePoolEntity;
import net.ivoa.calycopis.broker.engine.entities.compute.pool.simple.SimpleComputeResourcePoolEntityFactory;
import net.ivoa.calycopis.broker.spring.webapp.error.BrokerProblemException;
import net.ivoa.calycopis.broker.spring.webapp.error.ProblemType;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeMemoryCeilingPolicyCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeMemoryCeilingPolicyUpdate;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeMemoryFloorPolicyCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeMemoryFloorPolicyUpdate;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeOwnerPolicyCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeOwnerPolicyUpdate;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputePolicyCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeTimeWindowPolicyCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeTimeWindowPolicyUpdate;
import net.ivoa.calycopis.adminapi.spring.model.AdminUpdate;

/**
 * Admin operations for compute pool policies.
 *
 */
@Slf4j
@Service
public class ComputePolicyAdminService
    {

    private final SimpleComputeResourcePoolEntityFactory poolFactory;

    private final SimpleComputePoolPolicyEntityFactory policyFactory;

    public ComputePolicyAdminService(
        final SimpleComputeResourcePoolEntityFactory poolFactory,
        final SimpleComputePoolPolicyEntityFactory policyFactory
        ){
        this.poolFactory = poolFactory;
        this.policyFactory = policyFactory;
        }

    /**
     * List the policies of one pool.
     *
     */
    public List<SimpleComputePoolPolicyEntity> list(final UUID poolIdentifier)
        {
        SimpleComputeResourcePoolEntity pool = this.findPool(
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
    public SimpleComputePoolPolicyEntity create(
        final UUID poolIdentifier,
        final AdminComputePolicyCreate request
        ){
        SimpleComputeResourcePoolEntity pool = this.findPool(
            poolIdentifier
            );
        PolicyValues policy = this.values(
            request
            );
        if (this.policyFactory.findByName(pool, policy.name()).isPresent())
            {
            throw new BrokerProblemException(
                ProblemType.POLICY_NAME_IN_USE,
                "A policy named [" + policy.name() + "] already exists in this pool."
                );
            }
        SimpleComputePoolPolicyEntity entity = this.policyFactory.create(
            pool,
            policy.kind(),
            policy.name(),
            policy.minimumMemory(),
            policy.maximumMemory(),
            policy.username(),
            policy.startHour(),
            policy.endHour()
            );
        log.info(
            "Created compute policy [{}] [{}] for pool [{}]",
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
    public SimpleComputePoolPolicyEntity select(final UUID identifier)
        {
        return this.find(
            identifier
            );
        }

    /**
     * Change one policy.
     *
     */
    public SimpleComputePoolPolicyEntity update(
        final UUID identifier,
        final AdminUpdate request
        ){
        SimpleComputePoolPolicyEntity entity = this.find(
            identifier
            );
        PolicyValues policy = this.values(
            request
            );
        Optional<SimpleComputePoolPolicyEntity> named = this.policyFactory.findByName(
            entity.getPool(),
            policy.name()
            );
        if (named.isPresent() && !named.get().getUuid().equals(entity.getUuid()))
            {
            throw new BrokerProblemException(
                ProblemType.POLICY_NAME_IN_USE,
                "A policy named [" + policy.name() + "] already exists in this pool."
                );
            }
        entity = this.policyFactory.update(
            entity,
            policy.kind(),
            policy.name(),
            policy.minimumMemory(),
            policy.maximumMemory(),
            policy.username(),
            policy.startHour(),
            policy.endHour()
            );
        log.info(
            "Updated compute policy [{}] [{}]",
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
        SimpleComputePoolPolicyEntity entity = this.find(
            identifier
            );
        this.policyFactory.delete(
            entity
            );
        log.info(
            "Deleted compute policy [{}] [{}]",
            entity.getName(),
            entity.getUuid()
            );
        }

    /**
     * Resolve the pool named in the path.
     *
     */
    private SimpleComputeResourcePoolEntity findPool(final UUID identifier)
        {
        Optional<SimpleComputeResourcePoolEntity> selected = this.poolFactory.select(
            identifier
            );
        if (selected.isEmpty())
            {
            throw new BrokerProblemException(
                ProblemType.POOL_NOT_FOUND,
                "No compute pool with identifier [" + identifier + "]."
                );
            }
        return selected.get();
        }

    /**
     * Resolve the policy named in the path.
     *
     */
    private SimpleComputePoolPolicyEntity find(final UUID identifier)
        {
        Optional<SimpleComputePoolPolicyEntity> selected = this.policyFactory.select(
            identifier
            );
        if (selected.isEmpty())
            {
            throw new BrokerProblemException(
                ProblemType.POLICY_NOT_FOUND,
                "No compute policy with identifier [" + identifier + "]."
                );
            }
        return selected.get();
        }

    /**
     * Extract and validate a policy create request.
     *
     */
    private PolicyValues values(final AdminComputePolicyCreate request)
        {
        if (request instanceof AdminComputeMemoryFloorPolicyCreate floor)
            {
            return validate(
                SimpleComputePoolPolicyKind.MEMORY_FLOOR,
                request.getName(),
                floor.getMinimumMemory(),
                null,
                null,
                null,
                null
                );
            }
        if (request instanceof AdminComputeMemoryCeilingPolicyCreate ceiling)
            {
            return validate(
                SimpleComputePoolPolicyKind.MEMORY_CEILING,
                request.getName(),
                null,
                ceiling.getMaximumMemory(),
                null,
                null,
                null
                );
            }
        if (request instanceof AdminComputeOwnerPolicyCreate owner)
            {
            return validate(
                SimpleComputePoolPolicyKind.OWNER,
                request.getName(),
                null,
                null,
                owner.getUsername(),
                null,
                null
                );
            }
        if (request instanceof AdminComputeTimeWindowPolicyCreate window)
            {
            return validate(
                SimpleComputePoolPolicyKind.TIME_WINDOW,
                request.getName(),
                null,
                null,
                null,
                window.getStartHour(),
                window.getEndHour()
                );
            }
        throw new BrokerProblemException(
            ProblemType.INVALID_POLICY,
            "Unknown compute pool policy kind [" + request.getKind() + "]."
            );
        }

    /**
     * Extract and validate a policy update request.
     *
     */
    private PolicyValues values(final AdminUpdate request)
        {
        if (request instanceof AdminComputeMemoryFloorPolicyUpdate floor)
            {
            return validate(
                SimpleComputePoolPolicyKind.MEMORY_FLOOR,
                floor.getName(),
                floor.getMinimumMemory(),
                null,
                null,
                null,
                null
                );
            }
        if (request instanceof AdminComputeMemoryCeilingPolicyUpdate ceiling)
            {
            return validate(
                SimpleComputePoolPolicyKind.MEMORY_CEILING,
                ceiling.getName(),
                null,
                ceiling.getMaximumMemory(),
                null,
                null,
                null
                );
            }
        if (request instanceof AdminComputeOwnerPolicyUpdate owner)
            {
            return validate(
                SimpleComputePoolPolicyKind.OWNER,
                owner.getName(),
                null,
                null,
                owner.getUsername(),
                null,
                null
                );
            }
        if (request instanceof AdminComputeTimeWindowPolicyUpdate window)
            {
            return validate(
                SimpleComputePoolPolicyKind.TIME_WINDOW,
                window.getName(),
                null,
                null,
                null,
                window.getStartHour(),
                window.getEndHour()
                );
            }
        throw new BrokerProblemException(
            ProblemType.INVALID_POLICY,
            "The update command is not a compute pool policy update."
            );
        }

    /**
     * Validate and trim the fields of a policy request.
     *
     */
    private static PolicyValues validate(
        final SimpleComputePoolPolicyKind kind,
        final String name,
        final Long minimumMemory,
        final Long maximumMemory,
        final String username,
        final Integer startHour,
        final Integer endHour
        ){
        Optional<String> error = SimpleComputePoolPolicyValidation.validate(
            kind.getConfigName(),
            name,
            minimumMemory,
            maximumMemory,
            username,
            startHour,
            endHour
            );
        if (error.isPresent())
            {
            throw new BrokerProblemException(
                ProblemType.INVALID_POLICY,
                error.get()
                );
            }
        return new PolicyValues(
            kind,
            name.trim(),
            minimumMemory,
            maximumMemory,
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
        SimpleComputePoolPolicyKind kind,
        String name,
        Long minimumMemory,
        Long maximumMemory,
        String username,
        Integer startHour,
        Integer endHour
        )
        {
        }

    }
