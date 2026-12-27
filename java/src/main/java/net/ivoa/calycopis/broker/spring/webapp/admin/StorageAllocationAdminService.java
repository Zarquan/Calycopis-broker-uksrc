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
import net.ivoa.calycopis.broker.engine.entities.storage.allocation.simple.SimpleStorageAllocationEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.allocation.simple.SimpleStorageAllocationEntityFactory;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntityFactory;
import net.ivoa.calycopis.broker.engine.entities.storage.simple.SimpleStorageReservation;
import net.ivoa.calycopis.broker.engine.functional.booking.BookingTransactionHandler;
import net.ivoa.calycopis.broker.spring.webapp.error.BrokerProblemException;
import net.ivoa.calycopis.broker.spring.webapp.error.ProblemType;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageAllocationCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageAllocationUpdate;

/**
 * Admin operations for storage allocations.
 *
 */
@Slf4j
@Service
public class StorageAllocationAdminService
    {

    private final SimpleStorageResourcePoolEntityFactory poolFactory;

    private final SimpleStorageAllocationEntityFactory allocationFactory;

    private final BookingTransactionHandler bookingTransactionHandler;

    /**
     * No allocation has this identifier, so excluding it leaves every stored
     * allocation in the supply when a new allocation is checked.
     *
     */
    private static final UUID NO_ALLOCATION = new UUID(0L, 0L);

    public StorageAllocationAdminService(
        final SimpleStorageResourcePoolEntityFactory poolFactory,
        final SimpleStorageAllocationEntityFactory allocationFactory,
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
    public List<SimpleStorageAllocationEntity> list(final UUID poolIdentifier)
        {
        SimpleStorageResourcePoolEntity pool = this.findPool(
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
    public SimpleStorageAllocationEntity create(
        final UUID poolIdentifier,
        final AdminStorageAllocationCreate request
        ){
        SimpleStorageResourcePoolEntity pool = this.findPool(
            poolIdentifier
            );
        AllocationValues values = validate(
            request.getSize(),
            request.getStart(),
            request.getEnd()
            );
        SimpleStorageAllocationEntity entity = this.bookingTransactionHandler.book(
            SimpleStorageReservation.KIND_DISCRIMINATOR.toString(),
            () -> {
                if (this.allocationFactory.wouldOverCommit(
                    pool.getUuid(),
                    NO_ALLOCATION,
                    values.size(),
                    values.start(),
                    values.end()
                    ))
                    {
                    throw new BrokerProblemException(
                        ProblemType.STORAGE_ALLOCATION_OVERCOMMITTED,
                        "Creating storage allocation for pool [" + poolIdentifier + "] would over-commit it."
                        );
                    }
                return this.allocationFactory.create(
                    pool,
                    values.size(),
                    values.start(),
                    values.end()
                    );
                }
            );
        log.info(
            "Created storage allocation [{}] for pool [{}]",
            entity.getUuid(),
            pool.getUuid()
            );
        return entity;
        }

    /**
     * Select one allocation.
     *
     */
    public SimpleStorageAllocationEntity select(final UUID identifier)
        {
        return this.find(
            identifier
            );
        }

    /**
     * Update the size and the window of one allocation.
     *
     */
    public SimpleStorageAllocationEntity update(
        final UUID identifier,
        final AdminStorageAllocationUpdate request
        ){
        AllocationValues values = validate(
            request.getSize(),
            request.getStart(),
            request.getEnd()
            );
        SimpleStorageAllocationEntity updated = this.bookingTransactionHandler.book(
            SimpleStorageReservation.KIND_DISCRIMINATOR.toString(),
            () -> {
                SimpleStorageAllocationEntity entity = this.find(
                    identifier
                    );
                if (this.allocationFactory.wouldOverCommit(
                    entity.getPool().getUuid(),
                    entity.getUuid(),
                    values.size(),
                    values.start(),
                    values.end()
                    ))
                    {
                    throw new BrokerProblemException(
                        ProblemType.STORAGE_ALLOCATION_OVERCOMMITTED,
                        "Updating storage allocation [" + identifier + "] would over-commit its pool."
                        );
                    }
                return this.allocationFactory.update(
                    entity,
                    values.size(),
                    values.start(),
                    values.end()
                    );
                }
            );
        log.info(
            "Updated storage allocation [{}]",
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
            SimpleStorageReservation.KIND_DISCRIMINATOR.toString(),
            () -> {
                SimpleStorageAllocationEntity entity = this.find(
                    identifier
                    );
                if (this.allocationFactory.wouldOverCommit(
                    entity.getPool().getUuid(),
                    entity.getUuid(),
                    0L,
                    Instant.EPOCH,
                    null
                    ))
                    {
                    throw new BrokerProblemException(
                        ProblemType.STORAGE_ALLOCATION_OVERCOMMITTED,
                        "Deleting storage allocation [" + identifier + "] would over-commit its pool."
                        );
                    }
                this.allocationFactory.delete(
                    entity
                    );
                return null;
                }
            );
        log.info(
            "Deleted storage allocation [{}]",
            identifier
            );
        }

    /**
     * Resolve the pool named in the path.
     *
     */
    private SimpleStorageResourcePoolEntity findPool(final UUID identifier)
        {
        Optional<SimpleStorageResourcePoolEntity> pool = this.poolFactory.select(
            identifier
            );
        if (pool.isEmpty())
            {
            throw new BrokerProblemException(
                ProblemType.STORAGE_POOL_NOT_FOUND,
                "No storage pool with identifier [" + identifier + "]."
                );
            }
        return pool.get();
        }

    /**
     * Resolve the allocation named by an identifier.
     *
     */
    private SimpleStorageAllocationEntity find(final UUID identifier)
        {
        Optional<SimpleStorageAllocationEntity> entity = this.allocationFactory.select(
            identifier
            );
        if (entity.isEmpty())
            {
            throw new BrokerProblemException(
                ProblemType.STORAGE_ALLOCATION_NOT_FOUND,
                "No storage allocation with identifier [" + identifier + "]."
                );
            }
        return entity.get();
        }

    /**
     * Validate the size and window of a storage allocation request.
     *
     */
    private static AllocationValues validate(
        final Long size,
        final Instant start,
        final Instant end
        ){
        if (size == null || size.longValue() <= 0L)
            {
            throw new BrokerProblemException(
                ProblemType.INVALID_STORAGE_ALLOCATION,
                "A storage allocation needs a positive size."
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
                ProblemType.INVALID_STORAGE_ALLOCATION,
                "A storage allocation must end after it starts."
                );
            }
        return new AllocationValues(
            size.longValue(),
            effectiveStart,
            end
            );
        }

    /**
     * A validated storage allocation request.
     *
     */
    private record AllocationValues(
        long size,
        Instant start,
        Instant end
        )
        {
        }

    }
