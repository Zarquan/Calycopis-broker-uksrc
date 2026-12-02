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

package net.ivoa.calycopis.broker.engine.entities.storage;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import net.ivoa.calycopis.broker.engine.entities.storage.pool.AbstractStorageResourcePoolEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;
import net.ivoa.calycopis.broker.engine.functional.validator.Validator;
import net.ivoa.calycopis.openapi.spring.model.IvoaSimpleStorageResource;

/**
 * Tests for the storage reservation validator result.
 *
 */
public class AbstractStorageReservationValidatorResultTest
    {

    @Test
    public void testAcceptedResultDefaultsToVolume()
        {
        AbstractStorageReservationValidator.ResultBean result = new AbstractStorageReservationValidator.ResultBean(
            Validator.ResultEnum.ACCEPTED,
            new IvoaSimpleStorageResource()
            );
        Assertions.assertEquals(
            StorageClass.VOLUME,
            result.getStorageClass()
            );
        Assertions.assertNull(
            result.getPool()
            );
        }

    @Test
    public void testResultCarriesClassAndPool()
        {
        AbstractStorageResourcePoolEntity pool = Mockito.mock(
            AbstractStorageResourcePoolEntity.class
            );
        AbstractStorageReservationValidator.ResultBean result = new AbstractStorageReservationValidator.ResultBean(
            Validator.ResultEnum.ACCEPTED,
            new IvoaSimpleStorageResource()
            );
        result.setStorageClass(
            StorageClass.BIND
            );
        result.setPool(
            pool
            );
        Assertions.assertEquals(
            StorageClass.BIND,
            result.getStorageClass()
            );
        Assertions.assertSame(
            pool,
            result.getPool()
            );
        }

    }
