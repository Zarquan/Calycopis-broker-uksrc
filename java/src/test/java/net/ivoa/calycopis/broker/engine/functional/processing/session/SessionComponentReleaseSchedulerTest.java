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
 *     }
 *   ]
 *
 */

package net.ivoa.calycopis.broker.engine.functional.processing.session;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import net.ivoa.calycopis.broker.engine.entities.compute.AbstractComputeReservationEntity;
import net.ivoa.calycopis.broker.engine.entities.data.AbstractDataResourceEntity;
import net.ivoa.calycopis.broker.engine.entities.executable.AbstractExecutableEntity;
import net.ivoa.calycopis.broker.engine.entities.session.simple.SimpleExecutionSessionEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationEntity;
import net.ivoa.calycopis.broker.engine.functional.platform.Platform;
import net.ivoa.calycopis.broker.engine.functional.processing.ProcessingRequestFactory;
import net.ivoa.calycopis.broker.engine.functional.processing.component.ComponentProcessingRequestFactory;

/**
 * Unit tests for the session component release scheduler.
 *
 */
public class SessionComponentReleaseSchedulerTest
    {

    @Test
    public void testSchedulesEveryComponentWithoutChangingPhase()
        {
        Platform platform = Mockito.mock(
            Platform.class
            );
        ProcessingRequestFactory requestFactory = Mockito.mock(
            ProcessingRequestFactory.class
            );
        ComponentProcessingRequestFactory componentFactory = Mockito.mock(
            ComponentProcessingRequestFactory.class
            );
        Mockito.when(
            platform.getProcessingRequestFactory()
            ).thenReturn(
                requestFactory
                );
        Mockito.when(
            requestFactory.getComponentProcessingRequestFactory()
            ).thenReturn(
                componentFactory
                );

        SimpleExecutionSessionEntity session = Mockito.mock(
            SimpleExecutionSessionEntity.class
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
            session.getExecutable()
            ).thenReturn(
                executable
                );
        Mockito.when(
            session.getComputeReservation()
            ).thenReturn(
                compute
                );
        Mockito.when(
            session.getDataResources()
            ).thenReturn(
                List.of(data)
                );
        Mockito.when(
            session.getStorageReservations()
            ).thenReturn(
                List.of(storage)
                );

        SessionComponentReleaseScheduler.schedule(
            platform,
            session
            );

        Mockito.verify(
            componentFactory
            ).createReleaseComponentRequest(
                executable
                );
        Mockito.verify(
            componentFactory
            ).createReleaseComponentRequest(
                compute
                );
        Mockito.verify(
            componentFactory
            ).createReleaseComponentRequest(
                data
                );
        Mockito.verify(
            componentFactory
            ).createReleaseComponentRequest(
                storage
                );
        Mockito.verify(
            session,
            Mockito.never()
            ).setPhase(
                Mockito.any()
                );
        }
    }
