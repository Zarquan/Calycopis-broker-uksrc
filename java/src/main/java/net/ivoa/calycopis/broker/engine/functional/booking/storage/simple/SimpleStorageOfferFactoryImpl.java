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

import net.ivoa.calycopis.broker.engine.entities.profiling.ProfilingEntry;
import net.ivoa.calycopis.broker.engine.entities.profiling.ProfilingEntryFactory;
import net.ivoa.calycopis.broker.engine.entities.profiling.ProfilingTarget;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntity;
import net.ivoa.calycopis.broker.engine.functional.factory.FactoryBaseImpl;

/**
 * Engine-level SimpleStorageOffer factory.
 *
 */
public class SimpleStorageOfferFactoryImpl
extends FactoryBaseImpl
implements SimpleStorageOfferFactory
    {

    private final ProfilingEntryFactory profilingEntryFactory;

    private final SimpleStorageReservationQueryHandler queryHandler;

    /**
     * Public constructor.
     *
     */
    public SimpleStorageOfferFactoryImpl(
        final ProfilingEntryFactory profilingEntryFactory,
        final SimpleStorageReservationQueryHandler queryHandler
        ){
        this.profilingEntryFactory = profilingEntryFactory;
        this.queryHandler = queryHandler;
        }

    @Override
    public Iterable<SimpleStorageOffer> generate(
        final SimpleStorageResourceCriteria criteria,
        final SimpleStorageResourcePoolEntity pool,
        final ProfilingTarget target
        ){
        if (criteria == null)
            {
            throw new IllegalArgumentException(
                "A storage offer requires criteria"
                );
            }
        if (pool == null)
            {
            throw new IllegalArgumentException(
                "A storage offer requires a pool"
                );
            }
        if (target == null)
            {
            throw new IllegalArgumentException(
                "A storage offer requires a profiling target"
                );
            }

        ProfilingEntry profiling = this.profilingEntryFactory.create(
            this.getClass().getName(),
            "generate"
            );
        target.addProfilingEntry(
            profiling
            );
        try {
            return pool.makeOffers(
                criteria,
                this.queryHandler
                );
            }
        finally {
            profiling.end();
            }
        }
    }
