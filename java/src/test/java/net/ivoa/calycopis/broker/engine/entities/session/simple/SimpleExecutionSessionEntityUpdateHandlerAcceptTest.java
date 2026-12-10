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
 *     "interval": "2026-12-09T18:00:00/2026-12-09T20:00:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.2-rc.5",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 100,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-12-10T11:38:00/2026-12-10T13:00:00",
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

package net.ivoa.calycopis.broker.engine.entities.session.simple;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import net.ivoa.calycopis.broker.engine.entities.compute.AbstractComputeReservationEntity;
import net.ivoa.calycopis.broker.engine.entities.data.AbstractDataResourceEntity;
import net.ivoa.calycopis.broker.engine.entities.executable.AbstractExecutableEntity;
import net.ivoa.calycopis.broker.engine.entities.offerset.OfferSetEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationEntity;
import net.ivoa.calycopis.broker.engine.functional.platform.Platform;
import net.ivoa.calycopis.broker.engine.functional.processing.ProcessingRequestFactory;
import net.ivoa.calycopis.broker.engine.functional.processing.component.ComponentProcessingRequestFactory;
import net.ivoa.calycopis.broker.engine.functional.processing.session.SessionProcessingRequestFactory;
import net.ivoa.calycopis.openapi.spring.model.IvoaSimpleExecutionSessionPhase;

/**
 * Unit test for sibling rejection and release during acceptance.
 *
 */
public class SimpleExecutionSessionEntityUpdateHandlerAcceptTest
    {

    @Test
    public void testAcceptRejectsAndReleasesSiblings()
        {
        Platform platform = Mockito.mock(
            Platform.class
            );
        SimpleExecutionSessionEntityFactory sessionFactory = Mockito.mock(
            SimpleExecutionSessionEntityFactory.class
            );
        ProcessingRequestFactory requestFactory = Mockito.mock(
            ProcessingRequestFactory.class
            );
        SessionProcessingRequestFactory sessionRequests = Mockito.mock(
            SessionProcessingRequestFactory.class
            );
        ComponentProcessingRequestFactory componentRequests = Mockito.mock(
            ComponentProcessingRequestFactory.class
            );
        Mockito.when(
            platform.getExecutionSessionEntityFactory()
            ).thenReturn(
                sessionFactory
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
        Mockito.when(
            requestFactory.getComponentProcessingRequestFactory()
            ).thenReturn(
                componentRequests
                );

        OfferSetEntity offerSet = Mockito.mock(
            OfferSetEntity.class
            );
        Mockito.when(
            offerSet.getUuid()
            ).thenReturn(
                UUID.randomUUID()
                );

        SimpleExecutionSessionEntity accepted = Mockito.mock(
            SimpleExecutionSessionEntity.class
            );
        Mockito.when(
            accepted.getUuid()
            ).thenReturn(
                UUID.randomUUID()
                );
        Mockito.when(
            accepted.getPhase()
            ).thenReturn(
                IvoaSimpleExecutionSessionPhase.OFFERED
                );
        Mockito.when(
            accepted.getOfferSetEntity()
            ).thenReturn(
                offerSet
                );

        SimpleExecutionSessionEntity sibling = Mockito.mock(
            SimpleExecutionSessionEntity.class
            );
        Mockito.when(
            sibling.getUuid()
            ).thenReturn(
                UUID.randomUUID()
                );
        Mockito.when(
            sibling.getPhase()
            ).thenReturn(
                IvoaSimpleExecutionSessionPhase.OFFERED
                );
        Mockito.when(
            sessionFactory.refresh(
                sibling.getUuid()
                )
            ).thenReturn(
                Optional.of(sibling)
                );

        AbstractExecutableEntity executable = Mockito.mock(
            AbstractExecutableEntity.class
            );
        AbstractComputeReservationEntity compute = Mockito.mock(
            AbstractComputeReservationEntity.class
            );
        AbstractDataResourceEntity data = Mockito.mock(
            AbstractDataResourceEntity.class
            );
        AbstractStorageReservationEntity storage = Mockito.mock(
            AbstractStorageReservationEntity.class
            );
        Mockito.when(
            sibling.getExecutable()
            ).thenReturn(
                executable
                );
        Mockito.when(
            sibling.getComputeReservation()
            ).thenReturn(
                compute
                );
        Mockito.when(
            sibling.getDataResources()
            ).thenReturn(
                List.of(data)
                );
        Mockito.when(
            sibling.getStorageReservations()
            ).thenReturn(
                List.of(storage)
                );

        Mockito.when(
            offerSet.getOfferEntities()
            ).thenReturn(
                List.of(
                    accepted,
                    sibling
                    )
                );

        SimpleExecutionSessionEntityUpdateHandlerImpl handler = new SimpleExecutionSessionEntityUpdateHandlerImpl(
            platform
            );
        SimpleExecutionSessionEntity result = handler.accept(
            accepted
            );

        Mockito.verify(
            accepted
            ).setPhase(
                IvoaSimpleExecutionSessionPhase.ACCEPTED
                );
        Mockito.verify(
            sibling
            ).setPhase(
                IvoaSimpleExecutionSessionPhase.REJECTED
                );
        Mockito.verify(
            sessionFactory
            ).save(
                sibling
                );
        Mockito.verify(
            componentRequests
            ).createReleaseComponentRequest(
                executable
                );
        Mockito.verify(
            componentRequests
            ).createReleaseComponentRequest(
                compute
                );
        Mockito.verify(
            componentRequests
            ).createReleaseComponentRequest(
                data
                );
        Mockito.verify(
            componentRequests
            ).createReleaseComponentRequest(
                storage
                );
        Mockito.verify(
            sessionRequests
            ).createPrepareSessionRequest(
                accepted
                );
        org.junit.jupiter.api.Assertions.assertSame(
            accepted,
            result
            );
        }
    }
