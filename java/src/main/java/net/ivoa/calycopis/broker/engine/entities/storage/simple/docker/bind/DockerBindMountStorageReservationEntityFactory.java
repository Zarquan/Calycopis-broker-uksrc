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
 *     "interval": "2026-12-09T06:45:00/2026-12-09T07:35:00",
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
 *
 */

package net.ivoa.calycopis.broker.engine.entities.storage.simple.docker.bind;

import net.ivoa.calycopis.broker.engine.entities.session.simple.SimpleExecutionSessionEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationValidator;
import net.ivoa.calycopis.broker.engine.entities.storage.simple.SimpleStorageReservationEntityFactory;
import net.ivoa.calycopis.broker.engine.functional.booking.storage.simple.SimpleStorageOffer;

/**
 * 
 */
public interface DockerBindMountStorageReservationEntityFactory
extends SimpleStorageReservationEntityFactory
    {

    /**
     * Create a DockerBindMountStorageReservationEntity using the specified path.
     * 
     */
    public DockerBindMountStorageReservationEntity create(
        final SimpleExecutionSessionEntity session,
        final AbstractStorageReservationValidator.Result result,
        final String path
        );

    /**
     * Create a bind reservation from a storage offer and a path.
     *
     */
    public DockerBindMountStorageReservationEntity create(
        final SimpleExecutionSessionEntity session,
        final AbstractStorageReservationValidator.Result result,
        final SimpleStorageOffer offer,
        final String path
        );

    }
