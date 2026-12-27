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
 *       "value": 2,
 *       "units": "%"
 *       }
 *     }
 *   ]
 *
 */

package net.ivoa.calycopis.broker.spring.webapp.admin;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;
import net.ivoa.calycopis.broker.engine.entities.compute.allocation.simple.SimpleComputeAllocationEntity;
import net.ivoa.calycopis.broker.engine.entities.compute.allocation.simple.SimpleComputeAllocationEntityFactory;
import net.ivoa.calycopis.broker.engine.entities.compute.pool.simple.SimpleComputeResourcePoolEntity;
import net.ivoa.calycopis.broker.engine.entities.compute.pool.simple.SimpleComputeResourcePoolEntityFactory;
import net.ivoa.calycopis.broker.engine.entities.compute.simple.SimpleComputeReservation;
import net.ivoa.calycopis.broker.engine.functional.booking.BookingTransactionHandler;
import net.ivoa.calycopis.broker.spring.webapp.error.BrokerProblemException;
import net.ivoa.calycopis.broker.spring.webapp.error.ProblemType;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeAllocationCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeAllocationUpdate;

/**
 * Admin operations for compute allocations.
 *
 */
@Slf4j
@Service
public class ComputeAllocationAdminService
    {

    private final SimpleComputeResourcePoolEntityFactory poolFactory;

    private final SimpleComputeAllocationEntityFactory allocationFactory;

    private final BookingTransactionHandler bookingTransactionHandler;

    /**
     * No allocation has this identifier, so excluding it leaves every stored
     * allocation in the supply when a new allocation is checked.
     *
     */
    private static final UUID NO_ALLOCATION = new UUID(0L, 0L);

    public ComputeAllocationAdminService(
        final SimpleComputeResourcePoolEntityFactory poolFactory,
        final SimpleComputeAllocationEntityFactory allocationFactory,
        final BookingTransactionHandler bookingTransactionHandler
        ){
        this.poolFactory = poolFactory;
        this.allocationFactory = allocationFactory;
        this.bookingTransactionHandler = bookingTransactionHandler;
        }

    /**
     * List the allocations of one pool.
     *
     */
    public List<SimpleComputeAllocationEntity> list(final UUID poolIdentifier)
        {
        SimpleComputeResourcePoolEntity pool = this.findPool(
            poolIdentifier
            );
        return this.allocationFactory.list(
            pool
            );
        }

    /**
     * Create an allocation for one pool.
     *
     */
    public SimpleComputeAllocationEntity create(
        final UUID poolIdentifier,
        final AdminComputeAllocationCreate request
        ){
        SimpleComputeResourcePoolEntity pool = this.findPool(
            poolIdentifier
            );
        AllocationValues values = validate(
            request.getCores(),
            request.getMemory(),
            request.getStart(),
            request.getEnd()
            );
        SimpleComputeAllocationEntity entity = this.bookingTransactionHandler.book(
            SimpleComputeReservation.KIND_DISCRIMINATOR.toString(),
            () -> {
                if (this.allocationFactory.wouldOverCommit(
                    pool.getUuid(),
                    NO_ALLOCATION,
                    values.cores(),
                    values.memory(),
                    values.start(),
                    values.end()
                    ))
                    {
                    throw new BrokerProblemException(
                        ProblemType.ALLOCATION_OVERCOMMITTED,
                        "Creating compute allocation for pool [" + poolIdentifier + "] would over-commit it."
                        );
                    }
                return this.allocationFactory.create(
                    pool,
                    values.cores(),
                    values.memory(),
                    values.start(),
                    values.end()
                    );
                }
            );
        log.info(
            "Created compute allocation [{}] for pool [{}]",
            entity.getUuid(),
            pool.getUuid()
            );
        return entity;
        }

    /**
     * Select one allocation.
     *
     */
    public SimpleComputeAllocationEntity select(final UUID identifier)
        {
        return this.find(
            identifier
            );
        }

    /**
     * Update the sizes and the window of one allocation.
     *
     */
    public SimpleComputeAllocationEntity update(
        final UUID identifier,
        final AdminComputeAllocationUpdate request
        ){
        AllocationValues values = validate(
            request.getCores(),
            request.getMemory(),
            request.getStart(),
            request.getEnd()
            );
        SimpleComputeAllocationEntity updated = this.bookingTransactionHandler.book(
            SimpleComputeReservation.KIND_DISCRIMINATOR.toString(),
            () -> {
                SimpleComputeAllocationEntity entity = this.find(
                    identifier
                    );
                if (this.allocationFactory.wouldOverCommit(
                    entity.getPool().getUuid(),
                    entity.getUuid(),
                    values.cores(),
                    values.memory(),
                    values.start(),
                    values.end()
                    ))
                    {
                    throw new BrokerProblemException(
                        ProblemType.ALLOCATION_OVERCOMMITTED,
                        "Updating compute allocation [" + identifier + "] would over-commit its pool."
                        );
                    }
                return this.allocationFactory.update(
                    entity,
                    values.cores(),
                    values.memory(),
                    values.start(),
                    values.end()
                    );
                }
            );
        log.info(
            "Updated compute allocation [{}]",
            updated.getUuid()
            );
        return updated;
        }

    /**
     * Delete one allocation.
     *
     */
    public void delete(final UUID identifier)
        {
        this.bookingTransactionHandler.book(
            SimpleComputeReservation.KIND_DISCRIMINATOR.toString(),
            () -> {
                SimpleComputeAllocationEntity entity = this.find(
                    identifier
                    );
                if (this.allocationFactory.wouldOverCommit(
                    entity.getPool().getUuid(),
                    entity.getUuid(),
                    0L,
                    0L,
                    Instant.EPOCH,
                    null
                    ))
                    {
                    throw new BrokerProblemException(
                        ProblemType.ALLOCATION_OVERCOMMITTED,
                        "Deleting compute allocation [" + identifier + "] would over-commit its pool."
                        );
                    }
                this.allocationFactory.delete(
                    entity
                    );
                return null;
                }
            );
        log.info(
            "Deleted compute allocation [{}]",
            identifier
            );
        }

    /**
     * Resolve the pool named in the path.
     *
     */
    private SimpleComputeResourcePoolEntity findPool(final UUID identifier)
        {
        Optional<SimpleComputeResourcePoolEntity> pool = this.poolFactory.select(
            identifier
            );
        if (pool.isEmpty())
            {
            throw new BrokerProblemException(
                ProblemType.POOL_NOT_FOUND,
                "No compute pool with identifier [" + identifier + "]."
                );
            }
        return pool.get();
        }

    /**
     * Resolve the allocation named by an identifier.
     *
     */
    private SimpleComputeAllocationEntity find(final UUID identifier)
        {
        Optional<SimpleComputeAllocationEntity> entity = this.allocationFactory.select(
            identifier
            );
        if (entity.isEmpty())
            {
            throw new BrokerProblemException(
                ProblemType.ALLOCATION_NOT_FOUND,
                "No compute allocation with identifier [" + identifier + "]."
                );
            }
        return entity.get();
        }

    /**
     * Validate the sizes and window of a compute allocation request.
     *
     */
    private static AllocationValues validate(
        final Long cores,
        final Long memory,
        final Instant start,
        final Instant end
        ){
        if (cores == null || cores.longValue() <= 0L)
            {
            throw new BrokerProblemException(
                ProblemType.INVALID_ALLOCATION,
                "A compute allocation needs a positive number of cores."
                );
            }
        if (memory == null || memory.longValue() <= 0L)
            {
            throw new BrokerProblemException(
                ProblemType.INVALID_ALLOCATION,
                "A compute allocation needs a positive amount of memory."
                );
            }
        Instant effectiveStart = start;
        if (effectiveStart == null)
            {
            effectiveStart = Instant.now();
            }
        if (end != null && !end.isAfter(effectiveStart))
            {
            throw new BrokerProblemException(
                ProblemType.INVALID_ALLOCATION,
                "A compute allocation must end after it starts."
                );
            }
        return new AllocationValues(
            cores.longValue(),
            memory.longValue(),
            effectiveStart,
            end
            );
        }

    /**
     * A validated compute allocation request.
     *
     */
    private record AllocationValues(
        long cores,
        long memory,
        Instant start,
        Instant end
        )
        {
        }

    }
