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
 *     "interval": "2026-12-02T05:03:36/2026-12-02T05:55:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.0-rc.2",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 5,
 *       "units": "%"
 *       }
 *     }
 *   ]
 *
 */

package net.ivoa.calycopis.broker.engine.entities.storage.simple.docker.volume;

import lombok.extern.slf4j.Slf4j;
import net.ivoa.calycopis.broker.engine.entities.component.AbstractEntityRepository;
import net.ivoa.calycopis.broker.engine.entities.session.simple.SimpleExecutionSessionEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationValidator;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntityFactory;
import net.ivoa.calycopis.broker.engine.entities.storage.simple.docker.DockerSimpleStorageReservationEntityFactoryImpl;

/**
 * 
 */
@Slf4j
public class DockerVolumeMountStorageReservationEntityFactoryImpl
extends DockerSimpleStorageReservationEntityFactoryImpl
implements DockerVolumeMountStorageReservationEntityFactory
    {

    /**
     * Public constructor used by our Platform.
     *
     */
    public DockerVolumeMountStorageReservationEntityFactoryImpl(
        final AbstractEntityRepository<AbstractStorageReservationEntity> repository,
        final SimpleStorageResourcePoolEntityFactory poolFactory
        ){
        super(
            repository,
            poolFactory
            );
        }

    public DockerVolumeMountStorageReservationEntity create(
        final SimpleExecutionSessionEntity session,
        final AbstractStorageReservationValidator.Result result
        ){
        this.resolveDefaultPool(
            result
            );
        log.debug(
            "Creating DockerVolumeMountStorageReservationEntity for [{}]",
            result.getObject()
            );
        DockerVolumeMountStorageReservationEntity entity = this.repository.save(
            new DockerVolumeMountStorageReservationEntity(
                session,
                result
                )
            );
        return entity ;
        }
    }
