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
 *     along with this software.  If not, see <http://www.gnu.org/licenses/>.
 *   </meta:licence>
 * </meta:header>
 *
 * AIMetrics: [
 *     {
 *     "interval": "2026-12-10T11:38:00/2026-12-10T13:00:00",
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

package net.ivoa.calycopis.broker.engine.entities.session.simple;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import net.ivoa.calycopis.broker.engine.entities.offerset.OfferSetEntity;
import net.ivoa.calycopis.broker.engine.functional.booking.BookingTransactionHandler;
import net.ivoa.calycopis.broker.engine.functional.platform.Platform;
import net.ivoa.calycopis.broker.engine.functional.processing.ProcessingRequestFactory;
import net.ivoa.calycopis.broker.engine.functional.processing.session.SessionProcessingRequestFactory;
import net.ivoa.calycopis.openapi.spring.model.IvoaEnumValueUpdate;
import net.ivoa.calycopis.openapi.spring.model.IvoaSimpleExecutionSessionPhase;

/**
 * Tests for the accept lock key and the refreshed phase guard.
 *
 */
public class SimpleExecutionSessionEntityUpdateHandlerLockTest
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

    private IvoaEnumValueUpdate acceptedUpdate()
        {
        IvoaEnumValueUpdate update = new IvoaEnumValueUpdate();
        update.setKind("uri:enum-value-update");
        update.setPath("/phase");
        update.setValue("ACCEPTED");
        return update;
        }

    private Platform platform(
        final SimpleExecutionSessionEntity session,
        final SimpleExecutionSessionEntityFactory sessionFactory,
        final RecordingBookingHandler booking,
        final SessionProcessingRequestFactory sessionRequests
        ){
        Platform platform = Mockito.mock(
            Platform.class
            );
        Mockito.when(
            platform.getExecutionSessionEntityFactory()
            ).thenReturn(
                sessionFactory
                );
        Mockito.when(
            platform.getBookingTransactionHandler()
            ).thenReturn(
                booking
                );
        ProcessingRequestFactory requestFactory = Mockito.mock(
            ProcessingRequestFactory.class
            );
        Mockito.when(
            platform.getProcessingRequestFactory()
            ).thenReturn(
                requestFactory
                );
        Mockito.when(
            requestFactory.getSessionProcessingRequestFactory()
            ).thenReturn(
                sessionRequests
                );
        return platform;
        }

    @Test
    public void testAcceptUsesTheOfferSetLockKey()
        {
        SimpleExecutionSessionEntity session = Mockito.mock(
            SimpleExecutionSessionEntity.class
            );
        UUID sessionUuid = UUID.randomUUID();
        UUID offerSetUuid = UUID.randomUUID();
        OfferSetEntity offerSet = Mockito.mock(
            OfferSetEntity.class
            );
        Mockito.when(
            offerSet.getUuid()
            ).thenReturn(
                offerSetUuid
                );
        Mockito.when(
            offerSet.getOfferEntities()
            ).thenReturn(
                List.of(session)
                );
        Mockito.when(
            session.getUuid()
            ).thenReturn(
                sessionUuid
                );
        Mockito.when(
            session.getPhase()
            ).thenReturn(
                IvoaSimpleExecutionSessionPhase.OFFERED
                );
        Mockito.when(
            session.getOfferSetEntity()
            ).thenReturn(
                offerSet
                );

        SimpleExecutionSessionEntityFactory sessionFactory = Mockito.mock(
            SimpleExecutionSessionEntityFactory.class
            );
        Mockito.when(
            sessionFactory.select(sessionUuid)
            ).thenReturn(
                Optional.of(session)
                );
        Mockito.when(
            sessionFactory.refresh(sessionUuid)
            ).thenReturn(
                Optional.of(session)
                );
        Mockito.when(
            sessionFactory.save(session)
            ).thenReturn(
                session
                );

        RecordingBookingHandler booking = new RecordingBookingHandler();
        SessionProcessingRequestFactory sessionRequests = Mockito.mock(
            SessionProcessingRequestFactory.class
            );
        Platform platform = platform(
            session,
            sessionFactory,
            booking,
            sessionRequests
            );

        SimpleExecutionSessionEntityUpdateHandlerImpl handler = new SimpleExecutionSessionEntityUpdateHandlerImpl(
            platform
            );
        Optional<SimpleExecutionSessionEntity> result = handler.update(
            sessionUuid,
            acceptedUpdate()
            );

        Assertions.assertTrue(
            result.isPresent()
            );
        Assertions.assertEquals(
            List.of("urn:calycopis:offerset:" + offerSetUuid),
            booking.keys
            );
        Mockito.verify(
            sessionRequests
            ).createPrepareSessionRequest(
                session
                );
        }

    @Test
    public void testAcceptRefusesNonOfferedRefreshedSession()
        {
        SimpleExecutionSessionEntity session = Mockito.mock(
            SimpleExecutionSessionEntity.class
            );
        UUID sessionUuid = UUID.randomUUID();
        UUID offerSetUuid = UUID.randomUUID();
        OfferSetEntity offerSet = Mockito.mock(
            OfferSetEntity.class
            );
        Mockito.when(
            offerSet.getUuid()
            ).thenReturn(
                offerSetUuid
                );
        Mockito.when(
            offerSet.getOfferEntities()
            ).thenReturn(
                List.of(session)
                );
        Mockito.when(
            session.getUuid()
            ).thenReturn(
                sessionUuid
                );
        Mockito.when(
            session.getPhase()
            ).thenReturn(
                IvoaSimpleExecutionSessionPhase.REJECTED
                );
        Mockito.when(
            session.getOfferSetEntity()
            ).thenReturn(
                offerSet
                );

        SimpleExecutionSessionEntityFactory sessionFactory = Mockito.mock(
            SimpleExecutionSessionEntityFactory.class
            );
        Mockito.when(
            sessionFactory.select(sessionUuid)
            ).thenReturn(
                Optional.of(session)
                );
        Mockito.when(
            sessionFactory.refresh(sessionUuid)
            ).thenReturn(
                Optional.of(session)
                );

        RecordingBookingHandler booking = new RecordingBookingHandler();
        SessionProcessingRequestFactory sessionRequests = Mockito.mock(
            SessionProcessingRequestFactory.class
            );
        Platform platform = platform(
            session,
            sessionFactory,
            booking,
            sessionRequests
            );

        SimpleExecutionSessionEntityUpdateHandlerImpl handler = new SimpleExecutionSessionEntityUpdateHandlerImpl(
            platform
            );
        Assertions.assertThrows(
            InvalidExecutionSessionUpdateException.class,
            () -> handler.update(
                sessionUuid,
                acceptedUpdate()
                )
            );
        Mockito.verify(
            sessionFactory,
            Mockito.never()
            ).save(
                session
                );
        Mockito.verify(
            sessionRequests,
            Mockito.never()
            ).createPrepareSessionRequest(
                session
                );
        }
    }
