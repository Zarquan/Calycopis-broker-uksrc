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
 *     "interval": "2026-12-22T06:24:04/2026-12-22T08:00:00",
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

package net.ivoa.calycopis.broker.spring.metrics;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import net.ivoa.calycopis.broker.engine.functional.metrics.StoragePoolMetricsQueryHandler;
import net.ivoa.calycopis.broker.engine.functional.metrics.StoragePoolMetricsRow;

/**
 * Unit tests for the StoragePoolMetricsPublisher.
 *
 */
public class StoragePoolMetricsPublisherTest
    {

    private static final UUID POOL_A = UUID.fromString(
        "00000000-0000-4000-8000-00000000000a"
        );

    private static final UUID POOL_B = UUID.fromString(
        "00000000-0000-4000-8000-00000000000b"
        );

    private static final long BYTES_PER_GIB = 1_073_741_824L;

    /**
     * A query handler whose result can be replaced by each test.
     *
     */
    private static class FakeQueryHandler
    implements StoragePoolMetricsQueryHandler
        {

        private final UUID uuid = UUID.fromString(
            "00000000-0000-4000-8000-0000000000ff"
            );

        private List<StoragePoolMetricsRow> rows = new ArrayList<>();

        private RuntimeException failure;

        private int calls;

        @Override
        public UUID getUuid()
            {
            return this.uuid;
            }

        @Override
        public Iterable<StoragePoolMetricsRow> query(
            final String query
            ){
            this.calls++;
            if (this.failure != null)
                {
                throw this.failure;
                }
            return this.rows;
            }

        @Override
        public Iterable<StoragePoolMetricsRow> query(
            final String query,
            final Map<String, Object> params
            ){
            return query(
                query
                );
            }
        }

    /**
     * Find a gauge by its identifying tags.
     *
     */
    private static Gauge findGauge(
        final SimpleMeterRegistry registry,
        final UUID poolUuid,
        final String poolName,
        final String storageClass,
        final String state
        ){
        return registry.find(
            StoragePoolMetricsPublisher.BYTES_METRIC_NAME
            )
            .tags(
                StoragePoolMetricsPublisher.POOL_TAG, poolName,
                StoragePoolMetricsPublisher.POOL_UUID_TAG, poolUuid.toString(),
                StoragePoolMetricsPublisher.STORAGE_CLASS_TAG, storageClass,
                StoragePoolMetricsPublisher.STATE_TAG, state
                )
            .gauge();
        }

    /**
     * The publisher must register every gauge and expose the expected values.
     *
     */
    @Test
    public void testRefreshRegistersGauges()
        {
        final FakeQueryHandler handler = new FakeQueryHandler();
        handler.rows = List.of(
            new StoragePoolMetricsRow(
                POOL_A,
                "pool-a",
                "VOLUME",
                4L,
                1L
                )
            );

        final SimpleMeterRegistry registry = new SimpleMeterRegistry();
        final StoragePoolMetricsPublisher publisher = new StoragePoolMetricsPublisher(
            handler
            );

        publisher.bindTo(
            registry
            );
        publisher.refresh();

        Assertions.assertEquals(
            1,
            handler.calls
            );

        Assertions.assertEquals(
            4.0 * BYTES_PER_GIB,
            findGauge(registry, POOL_A, "pool-a", "VOLUME", StoragePoolMetricsPublisher.ALLOCATED_STATE).value(),
            0.0001
            );
        Assertions.assertEquals(
            1.0 * BYTES_PER_GIB,
            findGauge(registry, POOL_A, "pool-a", "VOLUME", StoragePoolMetricsPublisher.RESERVED_STATE).value(),
            0.0001
            );
        Assertions.assertEquals(
            3.0 * BYTES_PER_GIB,
            findGauge(registry, POOL_A, "pool-a", "VOLUME", StoragePoolMetricsPublisher.AVAILABLE_STATE).value(),
            0.0001
            );
        }

    /**
     * Available capacity must be negative when the pool is over-committed.
     *
     */
    @Test
    public void testAvailableCanBeNegative()
        {
        final FakeQueryHandler handler = new FakeQueryHandler();
        handler.rows = List.of(
            new StoragePoolMetricsRow(
                POOL_A,
                "pool-a",
                "BIND",
                2L,
                5L
                )
            );

        final SimpleMeterRegistry registry = new SimpleMeterRegistry();
        final StoragePoolMetricsPublisher publisher = new StoragePoolMetricsPublisher(
            handler
            );

        publisher.bindTo(
            registry
            );
        publisher.refresh();

        Assertions.assertEquals(
            -3.0 * BYTES_PER_GIB,
            findGauge(registry, POOL_A, "pool-a", "BIND", StoragePoolMetricsPublisher.AVAILABLE_STATE).value(),
            0.0001
            );
        }

    /**
     * A pool that disappears between refreshes must lose its gauges.
     *
     */
    @Test
    public void testRefreshRemovesStalePools()
        {
        final FakeQueryHandler handler = new FakeQueryHandler();
        handler.rows = List.of(
            new StoragePoolMetricsRow(POOL_A, "pool-a", "VOLUME", 8L, 3L),
            new StoragePoolMetricsRow(POOL_B, "pool-b", "BIND", 2L, 0L)
            );

        final SimpleMeterRegistry registry = new SimpleMeterRegistry();
        final StoragePoolMetricsPublisher publisher = new StoragePoolMetricsPublisher(
            handler
            );

        publisher.bindTo(
            registry
            );
        publisher.refresh();

        Assertions.assertNotNull(
            findGauge(registry, POOL_A, "pool-a", "VOLUME", StoragePoolMetricsPublisher.ALLOCATED_STATE)
            );
        Assertions.assertNotNull(
            findGauge(registry, POOL_B, "pool-b", "BIND", StoragePoolMetricsPublisher.ALLOCATED_STATE)
            );

        handler.rows = List.of(
            new StoragePoolMetricsRow(POOL_B, "pool-b", "BIND", 2L, 0L)
            );
        publisher.refresh();

        Assertions.assertNull(
            findGauge(registry, POOL_A, "pool-a", "VOLUME", StoragePoolMetricsPublisher.ALLOCATED_STATE)
            );
        Assertions.assertNull(
            findGauge(registry, POOL_A, "pool-a", "VOLUME", StoragePoolMetricsPublisher.RESERVED_STATE)
            );
        Assertions.assertNull(
            findGauge(registry, POOL_A, "pool-a", "VOLUME", StoragePoolMetricsPublisher.AVAILABLE_STATE)
            );
        Assertions.assertNotNull(
            findGauge(registry, POOL_B, "pool-b", "BIND", StoragePoolMetricsPublisher.ALLOCATED_STATE)
            );
        }

    /**
     * A refresh before bindTo must do nothing.
     *
     */
    @Test
    public void testRefreshBeforeBindIsNoOp()
        {
        final FakeQueryHandler handler = new FakeQueryHandler();
        handler.rows = List.of(
            new StoragePoolMetricsRow(POOL_A, "pool-a", "VOLUME", 8L, 3L)
            );

        final StoragePoolMetricsPublisher publisher = new StoragePoolMetricsPublisher(
            handler
            );

        publisher.refresh();

        Assertions.assertEquals(
            0,
            handler.calls
            );
        }

    /**
     * A query failure must leave the previous snapshot in place.
     *
     */
    @Test
    public void testFailureKeepsPreviousSnapshot()
        {
        final FakeQueryHandler handler = new FakeQueryHandler();
        handler.rows = List.of(
            new StoragePoolMetricsRow(POOL_A, "pool-a", "VOLUME", 4L, 1L)
            );

        final SimpleMeterRegistry registry = new SimpleMeterRegistry();
        final StoragePoolMetricsPublisher publisher = new StoragePoolMetricsPublisher(
            handler
            );

        publisher.bindTo(
            registry
            );
        publisher.refresh();

        handler.failure = new IllegalStateException(
            "Database unavailable"
            );
        publisher.refresh();

        Assertions.assertEquals(
            2,
            handler.calls
            );
        Assertions.assertEquals(
            4.0 * BYTES_PER_GIB,
            findGauge(registry, POOL_A, "pool-a", "VOLUME", StoragePoolMetricsPublisher.ALLOCATED_STATE).value(),
            0.0001
            );
        Assertions.assertEquals(
            1.0 * BYTES_PER_GIB,
            findGauge(registry, POOL_A, "pool-a", "VOLUME", StoragePoolMetricsPublisher.RESERVED_STATE).value(),
            0.0001
            );
        }

    /**
     * A later refresh must update the existing gauges rather than duplicate
     * them.
     *
     */
    @Test
    public void testRefreshUpdatesRatherThanDuplicates()
        {
        final FakeQueryHandler handler = new FakeQueryHandler();
        handler.rows = List.of(
            new StoragePoolMetricsRow(POOL_A, "pool-a", "VOLUME", 4L, 1L)
            );

        final SimpleMeterRegistry registry = new SimpleMeterRegistry();
        final StoragePoolMetricsPublisher publisher = new StoragePoolMetricsPublisher(
            handler
            );

        publisher.bindTo(
            registry
            );
        publisher.refresh();

        handler.rows = List.of(
            new StoragePoolMetricsRow(POOL_A, "pool-a", "VOLUME", 6L, 2L)
            );
        publisher.refresh();

        Assertions.assertEquals(
            3,
            registry.find(
                StoragePoolMetricsPublisher.BYTES_METRIC_NAME
                ).gauges().size()
            );
        Assertions.assertEquals(
            6.0 * BYTES_PER_GIB,
            findGauge(registry, POOL_A, "pool-a", "VOLUME", StoragePoolMetricsPublisher.ALLOCATED_STATE).value(),
            0.0001
            );
        Assertions.assertEquals(
            4.0 * BYTES_PER_GIB,
            findGauge(registry, POOL_A, "pool-a", "VOLUME", StoragePoolMetricsPublisher.AVAILABLE_STATE).value(),
            0.0001
            );
        }

    /**
     * The storage class must be carried as a gauge tag.
     *
     */
    @Test
    public void testGaugeCarriesStorageClassTag()
        {
        final FakeQueryHandler handler = new FakeQueryHandler();
        handler.rows = List.of(
            new StoragePoolMetricsRow(POOL_A, "pool-a", "BIND", 4L, 1L)
            );

        final SimpleMeterRegistry registry = new SimpleMeterRegistry();
        final StoragePoolMetricsPublisher publisher = new StoragePoolMetricsPublisher(
            handler
            );

        publisher.bindTo(
            registry
            );
        publisher.refresh();

        Assertions.assertNotNull(
            registry.find(
                StoragePoolMetricsPublisher.BYTES_METRIC_NAME
                )
                .tag(
                    StoragePoolMetricsPublisher.STORAGE_CLASS_TAG,
                    "BIND"
                    )
                .gauge()
            );
        }
    }
