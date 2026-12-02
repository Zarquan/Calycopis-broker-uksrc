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
 *       "value": 100,
 *       "units": "%"
 *       }
 *     }
 *   ]
 *
 */

package net.ivoa.calycopis.broker.engine.entities.storage;

import java.net.URI;
import java.util.List;

import net.ivoa.calycopis.broker.engine.entities.component.LifecycleComponent;
import net.ivoa.calycopis.broker.engine.entities.data.AbstractDataResourceEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.AbstractStorageResourcePool;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;
import net.ivoa.calycopis.broker.engine.entities.volume.AbstractVolumeMountEntity;

/**
 * 
 */
public interface AbstractStorageReservation
extends LifecycleComponent
    {
    
    /**
     * The webapp path for storage resources.
     * 
     */
    public static final URI WEBAPP_PATH = URI.create("storage/"); 
    
    /**
     * Get the storage pool this reservation was booked under.
     *
     */
    public AbstractStorageResourcePool getPool();

    /**
     * Get the storage class in force when this reservation was booked.
     *
     */
    public StorageClass getStorageClass();

    /**
     * Get a list of the data resources stored in this storage resource.
     * TODO make this more abstract.
     *
     */
    public List<AbstractDataResourceEntity> getDataResources();

    /**
     * Get the list of volume mounts this resource is attached to.
     * TODO make this more abstract.
     *
     */
    public List<AbstractVolumeMountEntity> getVolumeMounts();

    /**
     * Link this storage resource to a compute resource via
     * a platform-specific linker.
     * The storage entity uses the linker to contribute its
     * part of the volume mount specification.
     *
     */
    public void link(AbstractStorageLinker linker);

    }
