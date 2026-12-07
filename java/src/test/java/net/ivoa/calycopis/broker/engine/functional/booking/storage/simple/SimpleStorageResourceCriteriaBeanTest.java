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
 *     "interval": "2026-12-07T15:40:00/2026-12-07T16:25:00",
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

package net.ivoa.calycopis.broker.engine.functional.booking.storage.simple;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.threeten.extra.Interval;

import net.ivoa.calycopis.broker.engine.entities.identity.IdentityEntity;
import net.ivoa.calycopis.broker.engine.entities.offerset.OfferSetRequestParserContext;
import net.ivoa.calycopis.broker.engine.entities.offerset.OfferSetRequestParserContextImpl;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationValidator;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;
import net.ivoa.calycopis.openapi.spring.model.IvoaExecutionRequest;
import net.ivoa.calycopis.openapi.spring.model.IvoaSimpleStorageResource;
import net.ivoa.calycopis.openapi.spring.model.IvoaSimpleStorageSize;

/**
 * Unit tests for the storage booking criteria bean.
 *
 */
public class SimpleStorageResourceCriteriaBeanTest
    {

    /**
     * The fixed interval every test case uses.
     *
     */
    private static final Interval STORAGE_INTERVAL = Interval.of(
        Instant.parse("2026-12-07T16:00:00Z"),
        Duration.ofHours(1)
        );

    /**
     * A request context with a fixed start interval.
     *
     */
    private OfferSetRequestParserContext makeContext(final IdentityEntity owner)
        {
        OfferSetRequestParserContextImpl context = new OfferSetRequestParserContextImpl(
            new IvoaExecutionRequest(),
            owner
            );
        context.setStartInterval(
            Interval.of(
                Instant.parse("2026-12-07T16:00:00Z"),
                Duration.ofMinutes(5)
                )
            );
        return context;
        }

    /**
     * A result carrying one validated simple storage resource.
     *
     */
    private AbstractStorageReservationValidator.Result makeResult(
        final StorageClass storageClass,
        final IvoaSimpleStorageResource resource
        ){
        AbstractStorageReservationValidator.Result result = Mockito.mock(
            AbstractStorageReservationValidator.Result.class
            );
        Mockito.when(
            result.getStorageClass()
            ).thenReturn(
                storageClass
                );
        Mockito.when(
            result.getObject()
            ).thenReturn(
                resource
                );
        return result;
        }

    /**
     * A result without a size uses the broker default.
     *
     */
    @Test
    public void testMissingSizeUsesDefault()
        {
        SimpleStorageResourceCriteriaBean criteria = new SimpleStorageResourceCriteriaBean(
            makeContext(null),
            makeResult(
                StorageClass.VOLUME,
                new IvoaSimpleStorageResource()
                ),
            4,
            STORAGE_INTERVAL
            );
        Assertions.assertEquals(
            1L,
            criteria.getMinSize()
            );
        Assertions.assertEquals(
            1L,
            criteria.getMaxSize()
            );
        }

    /**
     * A minimum without a maximum uses the minimum for both sizes.
     *
     */
    @Test
    public void testMinimumOnlyUsesMinimumForMaximum()
        {
        SimpleStorageResourceCriteriaBean criteria = new SimpleStorageResourceCriteriaBean(
            makeContext(null),
            makeResult(
                StorageClass.VOLUME,
                new IvoaSimpleStorageResource().size(
                    new IvoaSimpleStorageSize().min(10L)
                    )
                ),
            4,
            STORAGE_INTERVAL
            );
        Assertions.assertEquals(
            10L,
            criteria.getMinSize()
            );
        Assertions.assertEquals(
            10L,
            criteria.getMaxSize()
            );
        }

    /**
     * A maximum below the minimum is raised to the minimum.
     *
     */
    @Test
    public void testMaximumBelowMinimumIsRaised()
        {
        SimpleStorageResourceCriteriaBean criteria = new SimpleStorageResourceCriteriaBean(
            makeContext(null),
            makeResult(
                StorageClass.VOLUME,
                new IvoaSimpleStorageResource().size(
                    new IvoaSimpleStorageSize().min(10L).max(5L)
                    )
                ),
            4,
            STORAGE_INTERVAL
            );
        Assertions.assertEquals(
            10L,
            criteria.getMinSize()
            );
        Assertions.assertEquals(
            10L,
            criteria.getMaxSize()
            );
        }

    /**
     * The bean carries the class, interval and limit from its inputs.
     *
     */
    @Test
    public void testBeanCarriesClassIntervalAndLimit()
        {
        SimpleStorageResourceCriteriaBean criteria = new SimpleStorageResourceCriteriaBean(
            makeContext(null),
            makeResult(
                StorageClass.BIND,
                new IvoaSimpleStorageResource().size(
                    new IvoaSimpleStorageSize().min(10L).max(20L)
                    )
                ),
            3,
            STORAGE_INTERVAL
            );
        Assertions.assertEquals(
            StorageClass.BIND,
            criteria.getStorageClass()
            );
        Assertions.assertEquals(
            STORAGE_INTERVAL,
            criteria.getStorageInterval()
            );
        Assertions.assertEquals(
            3,
            criteria.getOfferLimit()
            );
        Assertions.assertEquals(
            10L,
            criteria.getMinSize()
            );
        Assertions.assertEquals(
            20L,
            criteria.getMaxSize()
            );
        }

    /**
     * Owner and requested start interval delegate to the request context.
     *
     */
    @Test
    public void testOwnerAndStartIntervalDelegate()
        {
        IdentityEntity owner = Mockito.mock(
            IdentityEntity.class
            );
        OfferSetRequestParserContext context = makeContext(owner);
        SimpleStorageResourceCriteriaBean criteria = new SimpleStorageResourceCriteriaBean(
            context,
            makeResult(
                StorageClass.VOLUME,
                new IvoaSimpleStorageResource()
                ),
            4,
            STORAGE_INTERVAL
            );
        Assertions.assertSame(
            owner,
            criteria.getOwner()
            );
        Assertions.assertEquals(
            context.getStartInterval(),
            criteria.getStartInterval()
            );
        }

    /**
     * A missing request context, result, interval or class fails loudly.
     *
     */
    @Test
    public void testRequiredInputsAreChecked()
        {
        IvoaSimpleStorageResource resource = new IvoaSimpleStorageResource();
        Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> new SimpleStorageResourceCriteriaBean(
                null,
                makeResult(StorageClass.VOLUME, resource),
                4,
                STORAGE_INTERVAL
                )
            );
        Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> new SimpleStorageResourceCriteriaBean(
                makeContext(null),
                null,
                4,
                STORAGE_INTERVAL
                )
            );
        Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> new SimpleStorageResourceCriteriaBean(
                makeContext(null),
                makeResult(StorageClass.VOLUME, resource),
                4,
                null
                )
            );
        Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> new SimpleStorageResourceCriteriaBean(
                makeContext(null),
                makeResult(null, resource),
                4,
                STORAGE_INTERVAL
                )
            );
        }
    }
