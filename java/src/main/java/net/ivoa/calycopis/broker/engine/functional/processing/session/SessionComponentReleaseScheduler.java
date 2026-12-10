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

import lombok.extern.slf4j.Slf4j;
import net.ivoa.calycopis.broker.engine.entities.data.AbstractDataResourceEntity;
import net.ivoa.calycopis.broker.engine.entities.session.simple.SimpleExecutionSessionEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationEntity;
import net.ivoa.calycopis.broker.engine.functional.platform.Platform;

/**
 * Schedule release requests for every component in one execution session.
 *
 * The scheduler does not change the session phase. The caller owns expiry,
 * rejection or acceptance, and calls this after the phase transition.
 *
 */
@Slf4j
public final class SessionComponentReleaseScheduler
    {

    private SessionComponentReleaseScheduler()
        {
        }

    /**
     * Schedule a release request for the executable, compute reservation,
     * every data resource and every storage reservation.
     *
     */
    public static void schedule(
        final Platform platform,
        final SimpleExecutionSessionEntity session
        ){
        if (session == null)
            {
            return;
            }
        log.debug(
            "Scheduling [RELEASE] requests for session [{}][{}]",
            session.getUuid(),
            session.getPhase()
            );

        if (session.getExecutable() != null)
            {
            log.debug(
                "Scheduling [RELEASE] for executable [{}]",
                session.getExecutable().getUuid()
                );
            platform.getProcessingRequestFactory().getComponentProcessingRequestFactory().createReleaseComponentRequest(
                session.getExecutable()
                );
            }

        if (session.getComputeReservation() != null)
            {
            log.debug(
                "Scheduling [RELEASE] for compute reservation [{}]",
                session.getComputeReservation().getUuid()
                );
            platform.getProcessingRequestFactory().getComponentProcessingRequestFactory().createReleaseComponentRequest(
                session.getComputeReservation()
                );
            }

        for (AbstractDataResourceEntity dataResource : session.getDataResources())
            {
            log.debug(
                "Scheduling [RELEASE] for data resource [{}]",
                dataResource.getUuid()
                );
            platform.getProcessingRequestFactory().getComponentProcessingRequestFactory().createReleaseComponentRequest(
                dataResource
                );
            }

        for (AbstractStorageReservationEntity storageResource : session.getStorageReservations())
            {
            log.debug(
                "Scheduling [RELEASE] for storage reservation [{}]",
                storageResource.getUuid()
                );
            platform.getProcessingRequestFactory().getComponentProcessingRequestFactory().createReleaseComponentRequest(
                storageResource
                );
            }
        }
    }
