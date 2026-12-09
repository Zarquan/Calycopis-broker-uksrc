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
 *     "interval": "2026-12-09T06:45:00/2026-12-09T07:35:00",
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

package net.ivoa.calycopis.broker.engine.entities.offerset;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import net.ivoa.calycopis.broker.engine.entities.component.AbstractEntityRepository;
import net.ivoa.calycopis.broker.engine.entities.compute.simple.SimpleComputeReservation;
import net.ivoa.calycopis.broker.engine.entities.identity.IdentityEntity;
import net.ivoa.calycopis.broker.engine.entities.profiling.ProfilingEntryEntity;
import net.ivoa.calycopis.broker.engine.entities.profiling.ProfilingEntryFactory;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationValidator;
import net.ivoa.calycopis.broker.engine.entities.storage.simple.SimpleStorageReservation;
import net.ivoa.calycopis.broker.engine.functional.booking.BookingTransactionHandler;
import net.ivoa.calycopis.broker.engine.functional.booking.compute.simple.SimpleComputeOfferFactory;
import net.ivoa.calycopis.broker.engine.functional.platform.Platform;
import net.ivoa.calycopis.broker.engine.functional.platform.SessionTimingSettings;

/**
 * Unit tests for the transaction boundaries of the offer-set pipeline.
 *
 */
public class OfferSetEntityFactoryPipelineTest
    {

    private static class RecordingBookingHandler
    implements BookingTransactionHandler
        {
        private final List<String> keys = new ArrayList<String>();

        @Override
        public <T> T book(final String resourceType, final Supplier<T> booking)
            {
            this.keys.add(
                resourceType
                );
            return booking.get();
            }
        }

    private OfferSetEntityFactoryImpl factory(
        final OfferSetRequestParserContext context,
        final RecordingBookingHandler booking
        ){
        Platform platform = Mockito.mock(
            Platform.class
            );
        SimpleComputeOfferFactory computeFactory = Mockito.mock(
            SimpleComputeOfferFactory.class
            );
        Mockito.when(
            platform.getComputeOfferFactory()
            ).thenReturn(
                computeFactory
                );
        Mockito.when(
            computeFactory.generate(
                Mockito.any(),
                Mockito.anyInt(),
                Mockito.any()
                )
            ).thenReturn(
                Collections.emptyList()
                );
        SessionTimingSettings timings = Mockito.mock(
            SessionTimingSettings.class
            );
        Mockito.when(
            timings.getExpiredTimeoutSeconds()
            ).thenReturn(
                60L
                );
        Mockito.when(
            platform.getSessionTimingSettings()
            ).thenReturn(
                timings
                );

        ProfilingEntryFactory profilingFactory = Mockito.mock(
            ProfilingEntryFactory.class
            );
        Mockito.when(
            profilingFactory.create(
                Mockito.anyString(),
                Mockito.anyString()
                )
            ).thenReturn(
                new ProfilingEntryEntity(
                    "test",
                    "test"
                    )
                );

        @SuppressWarnings("unchecked")
        AbstractEntityRepository<OfferSetEntity> repository = Mockito.mock(
            AbstractEntityRepository.class
            );
        Mockito.when(
            repository.save(
                Mockito.any(OfferSetEntity.class)
                )
            ).thenAnswer(
                invocation -> invocation.getArgument(0)
                );

        return new OfferSetEntityFactoryImpl(
            platform,
            repository,
            Mockito.mock(OfferSetRequestParser.class),
            profilingFactory,
            booking
            );
        }

    private OfferSetRequestParserContext context(
        final boolean withStorage
        ){
        OfferSetRequestParserContext context = Mockito.mock(
            OfferSetRequestParserContext.class
            );
        Mockito.when(
            context.valid()
            ).thenReturn(
                true
                );
        Mockito.when(
            context.getOwner()
            ).thenReturn(
                Mockito.mock(IdentityEntity.class)
                );
        Mockito.when(
            context.getMessages()
            ).thenReturn(
                Collections.emptyList()
                );
        Mockito.when(
            context.getComputeValidatorResults()
            ).thenReturn(
                Collections.emptyList()
                );
        Mockito.when(
            context.getDataValidatorResults()
            ).thenReturn(
                Collections.emptyList()
                );
        Mockito.when(
            context.getVolumeValidatorResults()
            ).thenReturn(
                Collections.emptyList()
                );
        if (withStorage)
            {
            Mockito.when(
                context.getStorageValidatorResults()
                ).thenReturn(
                    List.of(
                        Mockito.mock(AbstractStorageReservationValidator.Result.class)
                        )
                    );
            }
        else {
            Mockito.when(
                context.getStorageValidatorResults()
                ).thenReturn(
                    Collections.emptyList()
                    );
            }
        return context;
        }

    @Test
    public void testComputeOnlyRunsComputeAndConfirmation()
        {
        RecordingBookingHandler booking = new RecordingBookingHandler();
        OfferSetEntityFactoryImpl factory = factory(
            context(false),
            booking
            );
        factory.create(
            context(false),
            0
            );
        Assertions.assertEquals(
            List.of(
                SimpleComputeReservation.KIND_DISCRIMINATOR.toString(),
                "urn:calycopis:offerset-confirmation"
                ),
            booking.keys
            );
        }

    @Test
    public void testStorageRunsAThirdTransaction()
        {
        RecordingBookingHandler booking = new RecordingBookingHandler();
        OfferSetEntityFactoryImpl factory = factory(
            context(true),
            booking
            );
        factory.create(
            context(true),
            1
            );
        Assertions.assertEquals(
            List.of(
                SimpleComputeReservation.KIND_DISCRIMINATOR.toString(),
                SimpleStorageReservation.KIND_DISCRIMINATOR.toString(),
                "urn:calycopis:offerset-confirmation"
                ),
            booking.keys
            );
        }
    }
