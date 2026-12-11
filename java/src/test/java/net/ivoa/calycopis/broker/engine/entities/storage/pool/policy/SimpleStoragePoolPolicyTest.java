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
 *     },
 *     {
 *     "interval": "2026-12-11T13:00:00/2026-12-11T18:00:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.2-rc.5",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 10,
 *       "units": "%"
 *       }
 *     }]
 *
 */

package net.ivoa.calycopis.broker.engine.entities.storage.pool.policy;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.threeten.extra.Interval;

import net.ivoa.calycopis.broker.engine.entities.pool.policy.ResourcePolicyResult;
import net.ivoa.calycopis.broker.engine.entities.pool.policy.ResourcePolicyResultEnum;
import net.ivoa.calycopis.broker.engine.entities.identity.IdentityEntity;
import net.ivoa.calycopis.broker.engine.entities.message.Message;
import net.ivoa.calycopis.broker.engine.entities.offerset.OfferSetRequestParserContext;
import net.ivoa.calycopis.broker.engine.entities.offerset.OfferSetRequestParserContextImpl;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationValidator;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;
import net.ivoa.calycopis.broker.engine.functional.booking.storage.simple.SimpleStorageResourceCriteria;
import net.ivoa.calycopis.openapi.spring.model.IvoaExecutionRequest;

/**
 * Unit tests for the storage policy decisions.
 *
 */
public class SimpleStoragePoolPolicyTest
    {

    private static final Interval STORAGE_INTERVAL = Interval.of(
        Instant.parse("2026-12-07T10:00:00Z"),
        Duration.ofHours(1)
        );

    private static class TestCriteria
    implements SimpleStorageResourceCriteria
        {
        private final OfferSetRequestParserContext requestContext;
        private final Long minSize;
        private final Long maxSize;

        private TestCriteria(
            final String username,
            final Long minSize,
            final Long maxSize,
            final Interval startInterval
            ){
            this.requestContext = new OfferSetRequestParserContextImpl(
                new IvoaExecutionRequest(),
                new IdentityEntity(username, null)
                );
            if (startInterval != null)
                {
                this.requestContext.setStartInterval(
                    startInterval
                    );
                }
            this.minSize = minSize;
            this.maxSize = maxSize;
            }

        @Override
        public OfferSetRequestParserContext getRequestContext()
            {
            return this.requestContext;
            }

        @Override
        public AbstractStorageReservationValidator.Result getResource()
            {
            return null;
            }

        @Override
        public int getOfferLimit()
            {
            return 4;
            }

        @Override
        public Interval getStorageInterval()
            {
            return STORAGE_INTERVAL;
            }

        @Override
        public StorageClass getStorageClass()
            {
            return StorageClass.VOLUME;
            }

        @Override
        public Long getMinSize()
            {
            return this.minSize;
            }

        @Override
        public Long getMaxSize()
            {
            return this.maxSize;
            }
        }

    private static List<Message> reasonsOf(final ResourcePolicyResult result)
        {
        List<Message> reasons = new ArrayList<Message>();
        for (Message message : result.getReasons())
            {
            reasons.add(
                message
                );
            }
        return reasons;
        }

    @Test
    public void testSizeFloorIsInclusive()
        {
        SizeFloorPolicy policy = new SizeFloorPolicy(
            "floor",
            8L
            );
        Assertions.assertEquals(
            ResourcePolicyResultEnum.ACCEPTED,
            policy.accepts(
                new TestCriteria("alice", 8L, 12L, STORAGE_INTERVAL)
                ).getResult()
            );
        ResourcePolicyResult declined = policy.accepts(
            new TestCriteria("alice", 7L, 7L, STORAGE_INTERVAL)
            );
        Assertions.assertEquals(
            ResourcePolicyResultEnum.DECLINED,
            declined.getResult()
            );
        Assertions.assertEquals(
            "floor",
            policy.getName()
            );
        Assertions.assertEquals(
            SizeFloorPolicy.REASON_TYPE,
            reasonsOf(declined).get(0).getType()
            );
        }

    @Test
    public void testSizeCeilingIsInclusive()
        {
        SizeCeilingPolicy policy = new SizeCeilingPolicy(
            "ceiling",
            4L
            );
        Assertions.assertEquals(
            ResourcePolicyResultEnum.ACCEPTED,
            policy.accepts(
                new TestCriteria("alice", 1L, 4L, STORAGE_INTERVAL)
                ).getResult()
            );
        ResourcePolicyResult declined = policy.accepts(
            new TestCriteria("alice", 5L, 5L, STORAGE_INTERVAL)
            );
        Assertions.assertEquals(
            ResourcePolicyResultEnum.DECLINED,
            declined.getResult()
            );
        Assertions.assertEquals(
            SizeCeilingPolicy.REASON_TYPE,
            reasonsOf(declined).get(0).getType()
            );
        }

    @Test
    public void testOwnerMatchesTheRequestOwner()
        {
        OwnerPolicy policy = new OwnerPolicy(
            "owner",
            "alice"
            );
        Assertions.assertEquals(
            ResourcePolicyResultEnum.ACCEPTED,
            policy.accepts(
                new TestCriteria("alice", 1L, 1L, STORAGE_INTERVAL)
                ).getResult()
            );
        ResourcePolicyResult declined = policy.accepts(
            new TestCriteria("bob", 1L, 1L, STORAGE_INTERVAL)
            );
        Assertions.assertEquals(
            ResourcePolicyResultEnum.DECLINED,
            declined.getResult()
            );
        Assertions.assertEquals(
            OwnerPolicy.REASON_TYPE,
            reasonsOf(declined).get(0).getType()
            );
        }

    @Test
    public void testTimeWindowIsStartInclusiveAndEndExclusive()
        {
        TimeWindowPolicy policy = new TimeWindowPolicy(
            "office-hours",
            9,
            17
            );
        Assertions.assertEquals(
            ResourcePolicyResultEnum.ACCEPTED,
            policy.accepts(
                new TestCriteria("alice", 1L, 1L, STORAGE_INTERVAL)
                ).getResult()
            );
        ResourcePolicyResult early = policy.accepts(
            new TestCriteria(
                "alice",
                1L,
                1L,
                Interval.of(
                    Instant.parse("2026-12-07T08:59:00Z"),
                    Duration.ofMinutes(5)
                    )
                )
            );
        Assertions.assertEquals(
            ResourcePolicyResultEnum.DECLINED,
            early.getResult()
            );
        Assertions.assertEquals(
            TimeWindowPolicy.REASON_TYPE,
            reasonsOf(early).get(0).getType()
            );
        }

    @Test
    public void testNullCriteriaIsDeclined()
        {
        Assertions.assertEquals(
            ResourcePolicyResultEnum.DECLINED,
            new SizeFloorPolicy("floor", 1L).accepts(null).getResult()
            );
        Assertions.assertEquals(
            ResourcePolicyResultEnum.DECLINED,
            new OwnerPolicy("owner", "alice").accepts(null).getResult()
            );
        Assertions.assertEquals(
            ResourcePolicyResultEnum.DECLINED,
            new TimeWindowPolicy("window", 9, 17).accepts(null).getResult()
            );
        }
    }
