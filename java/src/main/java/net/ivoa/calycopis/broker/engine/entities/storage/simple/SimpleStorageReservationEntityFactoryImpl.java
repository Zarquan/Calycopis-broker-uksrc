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
 *     "name": "Cursor CLI",
 *     "version": "2026.02.13-41ac335",
 *     "model": "Claude 4.6 Opus (Thinking)",
 *     "contribution": {
 *       "value": 50,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-12-02T05:03:36/2026-12-02T05:55:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.0-rc.2",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 10,
 *       "units": "%"
 *       }
 *     }
 *   ]
 *
 */

package net.ivoa.calycopis.broker.engine.entities.storage.simple;

import java.net.URI;

import lombok.extern.slf4j.Slf4j;
import net.ivoa.calycopis.broker.engine.entities.component.AbstractEntityRepository;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationEntityFactoryImpl;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationValidator;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntityFactory;

/**
 *
 */
@Slf4j
public abstract class SimpleStorageReservationEntityFactoryImpl
extends AbstractStorageReservationEntityFactoryImpl
implements SimpleStorageReservationEntityFactory
    {
    protected final SimpleStorageResourcePoolEntityFactory poolFactory;

    /**
     * Protected constructor.
     * 
     */
    protected SimpleStorageReservationEntityFactoryImpl(
        final AbstractEntityRepository<AbstractStorageReservationEntity> repository,
        final SimpleStorageResourcePoolEntityFactory poolFactory
        ){
        super(
            repository
            );
        this.poolFactory = poolFactory;
        }

    /**
     * Resolve and stamp the default pool for a direct-path result.
     *
     * The bootstrap creates default-volume and default-bind before requests
     * are served. A missing pool or a class mismatch is a programming error,
     * not a request error.
     *
     */
    protected SimpleStorageResourcePoolEntity resolveDefaultPool(
        final AbstractStorageReservationValidator.Result result
        ){
        StorageClass storageClass = result.getStorageClass();
        if (storageClass == null)
            {
            throw new IllegalStateException(
                "A storage reservation result requires a storage class"
                );
            }
        SimpleStorageResourcePoolEntity pool = this.poolFactory.findByName(
            storageClass.getDefaultPoolName()
            ).orElseThrow(
                () -> new IllegalStateException(
                    "No default storage pool named [" + storageClass.getDefaultPoolName() + "]"
                    )
                );
        if (pool.getStorageClass() != storageClass)
            {
            throw new IllegalStateException(
                "Default storage pool [" + pool.getName() + "] has class [" + pool.getStorageClass() + "], expected [" + storageClass + "]"
                );
            }
        result.setPool(
            pool
            );
        return pool;
        }

    @Override
    public URI getKind()
        {
        return SimpleStorageReservation.KIND_DISCRIMINATOR;
        }
    }
