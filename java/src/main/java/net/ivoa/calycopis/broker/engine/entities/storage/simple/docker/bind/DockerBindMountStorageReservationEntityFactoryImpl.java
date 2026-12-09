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
 *     },
 *     {
 *     "interval": "2026-12-09T06:45:00/2026-12-09T07:35:00",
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

package net.ivoa.calycopis.broker.engine.entities.storage.simple.docker.bind;

import net.ivoa.calycopis.broker.engine.functional.booking.storage.simple.SimpleStorageOffer;

import net.ivoa.calycopis.broker.engine.entities.component.AbstractEntityRepository;
import net.ivoa.calycopis.broker.engine.entities.session.simple.SimpleExecutionSessionEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationValidator;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationValidator.Result;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntityFactory;
import net.ivoa.calycopis.broker.engine.entities.storage.simple.docker.DockerSimpleStorageReservationEntityFactoryImpl;

/**
 * 
 */
public class DockerBindMountStorageReservationEntityFactoryImpl
extends DockerSimpleStorageReservationEntityFactoryImpl
implements DockerBindMountStorageReservationEntityFactory
    {

    /**
     * Public constructor used by our Platform.
     * 
     */
    public DockerBindMountStorageReservationEntityFactoryImpl(
        final AbstractEntityRepository<AbstractStorageReservationEntity> repository,
        final SimpleStorageResourcePoolEntityFactory poolFactory
        ){
        super(
            repository,
            poolFactory
            );
        }

    @Override
    public DockerBindMountStorageReservationEntity create(
        final SimpleExecutionSessionEntity session,
        final AbstractStorageReservationValidator.Result result,
        final String path
        ){
        this.resolveDefaultPool(
            result
            );
        DockerBindMountStorageReservationEntity entity = this.repository.save(
            new DockerBindMountStorageReservationEntity(
                session,
                result,
                path
                )
            );
        return entity ;
        }

    @Override
    public DockerBindMountStorageReservationEntity create(
        final SimpleExecutionSessionEntity session,
        final AbstractStorageReservationValidator.Result result,
        final SimpleStorageOffer offer,
        final String path
        ){
        DockerBindMountStorageReservationEntity entity = this.repository.save(
            new DockerBindMountStorageReservationEntity(
                session,
                result,
                offer,
                path
                )
            );
        this.flush();
        return entity;
        }

    @Override
    public AbstractStorageReservationEntity create(
        final SimpleExecutionSessionEntity session,
        final Result result
        ){
        throw new UnsupportedOperationException(
            "Creating DockerBindMountStorageReservationEntity with no path is not supported"
            );
        }

    @Override
    public AbstractStorageReservationEntity create(
        final SimpleExecutionSessionEntity session,
        final Result result,
        final SimpleStorageOffer offer
        ){
        throw new UnsupportedOperationException(
            "Creating DockerBindMountStorageReservationEntity with no path is not supported"
            );
        }
    }
