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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import net.ivoa.calycopis.broker.engine.entities.profiling.ProfilingEntry;
import net.ivoa.calycopis.broker.engine.entities.profiling.ProfilingEntryFactory;
import net.ivoa.calycopis.broker.engine.entities.profiling.ProfilingTarget;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntity;

/**
 * Unit tests for the storage offer factory.
 *
 */
public class SimpleStorageOfferFactoryTest
    {

    /**
     * The factory delegates to the pool and records its profiling entry.
     *
     */
    @Test
    public void testFactoryDelegatesAndProfiles()
        {
        ProfilingEntryFactory entryFactory = Mockito.mock(
            ProfilingEntryFactory.class
            );
        ProfilingEntry entry = Mockito.mock(
            ProfilingEntry.class
            );
        Mockito.when(
            entryFactory.create(
                Mockito.anyString(),
                Mockito.eq("generate")
                )
            ).thenReturn(
                entry
                );
        ProfilingTarget target = Mockito.mock(
            ProfilingTarget.class
            );
        SimpleStorageReservationQueryHandler handler = Mockito.mock(
            SimpleStorageReservationQueryHandler.class
            );
        SimpleStorageResourceCriteria criteria = Mockito.mock(
            SimpleStorageResourceCriteria.class
            );
        SimpleStorageResourcePoolEntity pool = Mockito.mock(
            SimpleStorageResourcePoolEntity.class
            );
        List<SimpleStorageOffer> expected = new ArrayList<SimpleStorageOffer>();
        Mockito.when(
            pool.makeOffers(
                criteria,
                handler
                )
            ).thenReturn(
                expected
                );

        SimpleStorageOfferFactoryImpl factory = new SimpleStorageOfferFactoryImpl(
            entryFactory,
            handler
            );
        Iterable<SimpleStorageOffer> actual = factory.generate(
            criteria,
            pool,
            target
            );
        Assertions.assertSame(
            expected,
            actual
            );
        Mockito.verify(
            target
            ).addProfilingEntry(
                entry
                );
        Mockito.verify(
            pool
            ).makeOffers(
                criteria,
                handler
                );
        Mockito.verify(
            entry
            ).end();
        }

    /**
     * Missing criteria, pool or target fails loudly.
     *
     */
    @Test
    public void testRequiredInputsAreChecked()
        {
        ProfilingEntryFactory entryFactory = Mockito.mock(
            ProfilingEntryFactory.class
            );
        SimpleStorageReservationQueryHandler handler = Mockito.mock(
            SimpleStorageReservationQueryHandler.class
            );
        ProfilingTarget target = Mockito.mock(
            ProfilingTarget.class
            );
        SimpleStorageResourcePoolEntity pool = Mockito.mock(
            SimpleStorageResourcePoolEntity.class
            );
        SimpleStorageResourceCriteria criteria = Mockito.mock(
            SimpleStorageResourceCriteria.class
            );
        SimpleStorageOfferFactoryImpl factory = new SimpleStorageOfferFactoryImpl(
            entryFactory,
            handler
            );
        Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> factory.generate(null, pool, target)
            );
        Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> factory.generate(criteria, null, target)
            );
        Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> factory.generate(criteria, pool, null)
            );
        }
    }
