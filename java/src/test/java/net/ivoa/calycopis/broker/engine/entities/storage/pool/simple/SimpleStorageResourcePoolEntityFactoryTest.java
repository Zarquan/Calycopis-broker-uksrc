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
 *     "interval": "2026-12-07T19:30:00/2026-12-07T20:00:00",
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

package net.ivoa.calycopis.broker.engine.entities.storage.pool.simple;

import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;

/**
 * Unit tests for the storage pool factory ordering and update.
 *
 */
public class SimpleStorageResourcePoolEntityFactoryTest
    {

    @Test
    public void testListEnabledUsesTheClassScopedOrderedQuery()
        {
        SimpleStorageResourcePoolEntityRepository repository = Mockito.mock(
            SimpleStorageResourcePoolEntityRepository.class
            );
        SimpleStorageResourcePoolEntity volume = new SimpleStorageResourcePoolEntity(
            "volume",
            "volume",
            StorageClass.VOLUME
            );
        Mockito.when(
            repository.findByEnabledTrueAndStorageClassOrderByPriorityAscNameAscUuidAsc(
                StorageClass.VOLUME
                )
            ).thenReturn(
                List.of(volume)
                );

        SimpleStorageResourcePoolEntityFactoryImpl factory = new SimpleStorageResourcePoolEntityFactoryImpl(
            repository
            );
        Assertions.assertEquals(
            List.of(volume),
            factory.listEnabled(StorageClass.VOLUME)
            );
        Mockito.verify(
            repository
            ).findByEnabledTrueAndStorageClassOrderByPriorityAscNameAscUuidAsc(
                StorageClass.VOLUME
                );
        }

    @Test
    public void testUpdateChangesPriorityAndEnabledAndSaves()
        {
        SimpleStorageResourcePoolEntityRepository repository = Mockito.mock(
            SimpleStorageResourcePoolEntityRepository.class
            );
        SimpleStorageResourcePoolEntity entity = new SimpleStorageResourcePoolEntity(
            "volume",
            "volume",
            StorageClass.VOLUME
            );
        Mockito.when(
            repository.save(entity)
            ).thenReturn(entity);

        SimpleStorageResourcePoolEntityFactoryImpl factory = new SimpleStorageResourcePoolEntityFactoryImpl(
            repository
            );
        SimpleStorageResourcePoolEntity updated = factory.update(
            entity,
            9,
            false
            );
        Assertions.assertEquals(
            9,
            updated.getPriority(),
            "The update must set the priority"
            );
        Assertions.assertFalse(
            updated.isEnabled(),
            "The update must set the enabled flag"
            );
        Mockito.verify(
            repository
            ).save(entity);
        }
    }
