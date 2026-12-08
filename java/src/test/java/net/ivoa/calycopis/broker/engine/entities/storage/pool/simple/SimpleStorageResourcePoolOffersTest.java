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

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.threeten.extra.Interval;

import net.ivoa.calycopis.broker.engine.entities.identity.IdentityEntity;
import net.ivoa.calycopis.broker.engine.entities.message.Message;
import net.ivoa.calycopis.broker.engine.entities.offerset.OfferSetRequestParserContext;
import net.ivoa.calycopis.broker.engine.entities.offerset.OfferSetRequestParserContextImpl;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationValidator;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.policy.SimpleStoragePoolPolicyEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.policy.SimpleStoragePoolPolicyKind;
import net.ivoa.calycopis.broker.engine.functional.booking.storage.simple.SimpleStorageOffer;
import net.ivoa.calycopis.broker.engine.functional.booking.storage.simple.SimpleStorageOfferBean;
import net.ivoa.calycopis.broker.engine.functional.booking.storage.simple.SimpleStorageReservationQueryHandler;
import net.ivoa.calycopis.broker.engine.functional.booking.storage.simple.SimpleStorageResourceCriteria;
import net.ivoa.calycopis.openapi.spring.model.IvoaExecutionRequest;

/**
 * Unit tests for the storage pool's makeOffers method.
 *
 */
public class SimpleStorageResourcePoolOffersTest
    {

    private static final UUID VOLUME_POOL_UUID = UUID.fromString(
        "44444444-4444-4444-8444-444444444444"
        );

    private static final UUID BIND_POOL_UUID = UUID.fromString(
        "55555555-5555-4555-8555-555555555555"
        );

    private static final Interval STORAGE_INTERVAL = Interval.of(
        Instant.parse("2026-12-07T16:00:00Z"),
        Duration.ofHours(1)
        );

    /**
     * A test pool with a persisted identifier.
     *
     */
    private static class TestPool
    extends SimpleStorageResourcePoolEntity
        {
        private TestPool(
            final UUID uuid,
            final String name,
            final StorageClass storageClass
            ){
            super(
                name,
                name,
                storageClass
                );
            this.uuid = uuid;
            }
        }

    /**
     * Criteria with fixed values, so the test does not need a request context.
     *
     */
    private static class TestCriteria
    implements SimpleStorageResourceCriteria
        {
        private final int offerLimit;
        private final StorageClass storageClass;
        private final OfferSetRequestParserContext requestContext;

        private TestCriteria(
            final int offerLimit,
            final StorageClass storageClass
            ){
            this(
                offerLimit,
                storageClass,
                null
                );
            }

        private TestCriteria(
            final int offerLimit,
            final StorageClass storageClass,
            final OfferSetRequestParserContext requestContext
            ){
            this.offerLimit = offerLimit;
            this.storageClass = storageClass;
            this.requestContext = requestContext;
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
            return this.offerLimit;
            }

        @Override
        public Interval getStorageInterval()
            {
            return STORAGE_INTERVAL;
            }

        @Override
        public StorageClass getStorageClass()
            {
            return this.storageClass;
            }

        @Override
        public Long getMinSize()
            {
            return 10L;
            }

        @Override
        public Long getMaxSize()
            {
            return 20L;
            }
        }

    /**
     * A query handler that records its queries and returns fixed offers.
     *
     */
    private static class RecordingQueryHandler
    implements SimpleStorageReservationQueryHandler
        {
        private final List<SimpleStorageOffer> offers;
        private final List<String> queries = new ArrayList<String>();

        private RecordingQueryHandler(final List<SimpleStorageOffer> offers)
            {
            this.offers = offers;
            }

        public List<String> getQueries()
            {
            return this.queries;
            }

        @Override
        public UUID getUuid()
            {
            return UUID.randomUUID();
            }

        @Override
        public Iterable<SimpleStorageOffer> query(final String query)
            {
            this.queries.add(
                query
                );
            return this.offers;
            }

        @Override
        public Iterable<SimpleStorageOffer> query(final String query, final Map<String, Object> params)
            {
            this.queries.add(
                query
                );
            return this.offers;
            }
        }

    /**
     * A raw offer, without a pool or class, as a row mapper would build it.
     *
     */
    private static SimpleStorageOfferBean makeRawOffer(final String name)
        {
        return new SimpleStorageOfferBean(
            name,
            Interval.of(
                STORAGE_INTERVAL.getStart(),
                Duration.ZERO
                ),
            STORAGE_INTERVAL.toDuration(),
            10L,
            20L,
            null,
            null
            );
        }

    private List<SimpleStorageOffer> makeOffers(final int count)
        {
        List<SimpleStorageOffer> offers = new ArrayList<SimpleStorageOffer>();
        for (int index = 0; index < count; index++)
            {
            offers.add(
                makeRawOffer(
                    "offer-" + index
                    )
                );
            }
        return offers;
        }

    /**
     * A volume pool stamps its pool and class on a volume offer.
     *
     */
    @Test
    public void testVolumePoolOffersVolumeCriteria()
        {
        TestPool pool = new TestPool(
            VOLUME_POOL_UUID,
            "volume-pool",
            StorageClass.VOLUME
            );
        RecordingQueryHandler handler = new RecordingQueryHandler(
            makeOffers(2)
            );
        List<SimpleStorageOffer> offers = new ArrayList<SimpleStorageOffer>();
        for (SimpleStorageOffer offer : pool.makeOffers(
            new TestCriteria(4, StorageClass.VOLUME),
            handler
            ))
            {
            offers.add(
                offer
                );
            }
        Assertions.assertEquals(
            2,
            offers.size()
            );
        Assertions.assertEquals(
            1,
            handler.getQueries().size()
            );
        Assertions.assertTrue(
            handler.getQueries().get(0).contains(VOLUME_POOL_UUID.toString())
            );
        for (SimpleStorageOffer offer : offers)
            {
            Assertions.assertSame(
                pool,
                offer.getPool()
                );
            Assertions.assertEquals(
                StorageClass.VOLUME,
                offer.getStorageClass()
                );
            }
        }

    /**
     * A volume pool does not query for bind criteria.
     *
     */
    @Test
    public void testVolumePoolRejectsBindCriteria()
        {
        TestPool pool = new TestPool(
            VOLUME_POOL_UUID,
            "volume-pool",
            StorageClass.VOLUME
            );
        RecordingQueryHandler handler = new RecordingQueryHandler(
            makeOffers(2)
            );
        List<SimpleStorageOffer> offers = new ArrayList<SimpleStorageOffer>();
        for (SimpleStorageOffer offer : pool.makeOffers(
            new TestCriteria(4, StorageClass.BIND),
            handler
            ))
            {
            offers.add(
                offer
                );
            }
        Assertions.assertTrue(
            offers.isEmpty()
            );
        Assertions.assertTrue(
            handler.getQueries().isEmpty()
            );
        }

    /**
     * A bind pool stamps its pool and class on a bind offer.
     *
     */
    @Test
    public void testBindPoolOffersBindCriteria()
        {
        TestPool pool = new TestPool(
            BIND_POOL_UUID,
            "bind-pool",
            StorageClass.BIND
            );
        RecordingQueryHandler handler = new RecordingQueryHandler(
            makeOffers(1)
            );
        List<SimpleStorageOffer> offers = new ArrayList<SimpleStorageOffer>();
        for (SimpleStorageOffer offer : pool.makeOffers(
            new TestCriteria(4, StorageClass.BIND),
            handler
            ))
            {
            offers.add(
                offer
                );
            }
        Assertions.assertEquals(
            1,
            offers.size()
            );
        Assertions.assertSame(
            pool,
            offers.get(0).getPool()
            );
        Assertions.assertEquals(
            StorageClass.BIND,
            offers.get(0).getStorageClass()
            );
        Assertions.assertTrue(
            handler.getQueries().get(0).contains(BIND_POOL_UUID.toString())
            );
        }

    /**
     * A bind pool does not query for volume criteria.
     *
     */
    @Test
    public void testBindPoolRejectsVolumeCriteria()
        {
        TestPool pool = new TestPool(
            BIND_POOL_UUID,
            "bind-pool",
            StorageClass.BIND
            );
        RecordingQueryHandler handler = new RecordingQueryHandler(
            makeOffers(1)
            );
        List<SimpleStorageOffer> offers = new ArrayList<SimpleStorageOffer>();
        for (SimpleStorageOffer offer : pool.makeOffers(
            new TestCriteria(4, StorageClass.VOLUME),
            handler
            ))
            {
            offers.add(
                offer
                );
            }
        Assertions.assertTrue(
            offers.isEmpty()
            );
        Assertions.assertTrue(
            handler.getQueries().isEmpty()
            );
        }

    /**
     * A pool returns no more than the criteria offer limit.
     *
     */
    @Test
    public void testOfferLimitIsApplied()
        {
        TestPool pool = new TestPool(
            VOLUME_POOL_UUID,
            "volume-pool",
            StorageClass.VOLUME
            );
        RecordingQueryHandler handler = new RecordingQueryHandler(
            makeOffers(3)
            );
        List<SimpleStorageOffer> offers = new ArrayList<SimpleStorageOffer>();
        for (SimpleStorageOffer offer : pool.makeOffers(
            new TestCriteria(1, StorageClass.VOLUME),
            handler
            ))
            {
            offers.add(
                offer
                );
            }
        Assertions.assertEquals(
            1,
            offers.size()
            );
        }

    /**
     * Each pool queries with its own identifier, so its offers depend only on
     * its own allocations and reservations.
     *
     */
    @Test
    public void testEachPoolScopesTheQueryToItself()
        {
        TestPool volume = new TestPool(
            VOLUME_POOL_UUID,
            "volume-pool",
            StorageClass.VOLUME
            );
        TestPool bind = new TestPool(
            BIND_POOL_UUID,
            "bind-pool",
            StorageClass.BIND
            );
        RecordingQueryHandler handler = new RecordingQueryHandler(
            makeOffers(1)
            );
        volume.makeOffers(
            new TestCriteria(4, StorageClass.VOLUME),
            handler
            );
        bind.makeOffers(
            new TestCriteria(4, StorageClass.BIND),
            handler
            );
        Assertions.assertEquals(
            2,
            handler.getQueries().size()
            );
        Assertions.assertTrue(
            handler.getQueries().get(0).contains(VOLUME_POOL_UUID.toString())
            );
        Assertions.assertFalse(
            handler.getQueries().get(0).contains(BIND_POOL_UUID.toString())
            );
        Assertions.assertTrue(
            handler.getQueries().get(1).contains(BIND_POOL_UUID.toString())
            );
        Assertions.assertFalse(
            handler.getQueries().get(1).contains(VOLUME_POOL_UUID.toString())
            );
        }

    /**
     * A declining policy skips the query and records the pool and policy
     * messages.
     *
     */
    @Test
    public void testDecliningPolicySkipsQueryAndRecordsMessages()
        {
        TestPool pool = new TestPool(
            VOLUME_POOL_UUID,
            "volume-pool",
            StorageClass.VOLUME
            );
        pool.addPolicy(
            new SimpleStoragePoolPolicyEntity(
                pool,
                SimpleStoragePoolPolicyKind.SIZE_CEILING,
                "ceiling-4",
                null,
                4L,
                null,
                null,
                null
                )
            );
        OfferSetRequestParserContext request = new OfferSetRequestParserContextImpl(
            new IvoaExecutionRequest(),
            new IdentityEntity("alice", null)
            );
        RecordingQueryHandler handler = new RecordingQueryHandler(
            makeOffers(1)
            );
        List<SimpleStorageOffer> offers = new ArrayList<SimpleStorageOffer>();
        for (SimpleStorageOffer offer : pool.makeOffers(
            new TestCriteria(4, StorageClass.VOLUME, request),
            handler
            ))
            {
            offers.add(
                offer
                );
            }

        Assertions.assertTrue(
            offers.isEmpty(),
            "A declining policy must leave the pool with no offers"
            );
        Assertions.assertTrue(
            handler.getQueries().isEmpty(),
            "A declining policy must stop the pool before it runs a query"
            );

        List<Message> messages = new ArrayList<Message>();
        for (Message message : request.getMessages())
            {
            messages.add(
                message
                );
            }
        Assertions.assertEquals(
            2,
            messages.size(),
            "A decline must record one pool message and one policy reason"
            );
        Assertions.assertEquals(
            "urn:storage-pool-declined",
            messages.get(0).getType(),
            "The first message must name the declining pool"
            );
        Assertions.assertEquals(
            "Storage pool [${pool}] declined the request because policy [${policy}] rejected it.",
            messages.get(0).getTemplate(),
            "The pool message must carry its placeholders"
            );
        Assertions.assertEquals(
            "volume-pool",
            messages.get(0).getValues().get("pool"),
            "The pool message must carry the pool name"
            );
        Assertions.assertEquals(
            "ceiling-4",
            messages.get(0).getValues().get("policy"),
            "The pool message must carry the policy name"
            );
        Assertions.assertEquals(
            "urn:storage-policy-size-ceiling",
            messages.get(1).getType(),
            "The reason must carry the policy reason type"
            );
        }


    /**
     * A class mismatch short-circuits before policies and the query.
     *
     */
    @Test
    public void testClassMismatchSkipsPoliciesAndQuery()
        {
        TestPool pool = new TestPool(
            VOLUME_POOL_UUID,
            "volume-pool",
            StorageClass.VOLUME
            );
        pool.addPolicy(
            new SimpleStoragePoolPolicyEntity(
                pool,
                SimpleStoragePoolPolicyKind.SIZE_FLOOR,
                "floor-1",
                1L,
                null,
                null,
                null,
                null
                )
            );
        OfferSetRequestParserContext request = new OfferSetRequestParserContextImpl(
            new IvoaExecutionRequest(),
            new IdentityEntity("alice", null)
            );
        RecordingQueryHandler handler = new RecordingQueryHandler(
            makeOffers(1)
            );
        List<SimpleStorageOffer> offers = new ArrayList<SimpleStorageOffer>();
        for (SimpleStorageOffer offer : pool.makeOffers(
            new TestCriteria(4, StorageClass.BIND, request),
            handler
            ))
            {
            offers.add(
                offer
                );
            }

        Assertions.assertTrue(
            offers.isEmpty(),
            "A class mismatch must leave the pool with no offers"
            );
        Assertions.assertTrue(
            handler.getQueries().isEmpty(),
            "A class mismatch must not run a query"
            );
        Assertions.assertTrue(
            request.getMessages().iterator().hasNext() == false,
            "A class mismatch must not record a policy message"
            );
        }


    }
