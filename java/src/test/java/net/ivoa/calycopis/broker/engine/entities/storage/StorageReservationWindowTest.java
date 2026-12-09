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
 *     "interval": "2026-12-09T06:45:00/2026-12-09T07:35:00",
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

package net.ivoa.calycopis.broker.engine.entities.storage;

import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import net.ivoa.calycopis.broker.engine.entities.compute.AbstractComputeReservationEntity;
import net.ivoa.calycopis.broker.engine.entities.data.AbstractDataResourceValidator;

/**
 * Unit tests for the storage reservation window.
 *
 */
public class StorageReservationWindowTest
    {

    @Test
    public void testWindowUsesDataPreparationAndComputeRelease()
        {
        AbstractComputeReservationEntity compute = Mockito.mock(
            AbstractComputeReservationEntity.class
            );
        Mockito.when(compute.getPrepareStartInstantSeconds()).thenReturn(1000L);
        Mockito.when(compute.getAvailableStartInstantSeconds()).thenReturn(1100L);
        Mockito.when(compute.getAvailableDurationSeconds()).thenReturn(200L);
        Mockito.when(compute.getReleaseStartInstantSeconds()).thenReturn(1300L);
        Mockito.when(compute.getReleaseDurationSeconds()).thenReturn(10L);

        AbstractDataResourceValidator.Result data = Mockito.mock(
            AbstractDataResourceValidator.Result.class
            );
        Mockito.when(data.getPrepareDuration()).thenReturn(20L);

        AbstractStorageReservationValidator.Result storage = Mockito.mock(
            AbstractStorageReservationValidator.Result.class
            );
        Mockito.when(storage.getPrepareDuration()).thenReturn(5L);
        Mockito.when(storage.getReleaseDuration()).thenReturn(7L);
        Mockito.when(storage.getDataResourceResults()).thenReturn(List.of(data));

        StorageReservationWindow window = StorageReservationWindow.of(
            compute,
            storage
            );
        Assertions.assertEquals(975L, window.getPrepareStart());
        Assertions.assertEquals(980L, window.getAvailableStart());
        Assertions.assertEquals(1300L, window.getAvailableEnd());
        Assertions.assertEquals(1310L, window.getReleaseStart());
        Assertions.assertEquals(1317L, window.getReleaseEnd());
        Assertions.assertEquals(
            1317L - 975L,
            window.getInterval().getEnd().getEpochSecond()
                - window.getInterval().getStart().getEpochSecond()
            );
        }

    @Test
    public void testNullInputsAreRefused()
        {
        AbstractComputeReservationEntity compute = Mockito.mock(
            AbstractComputeReservationEntity.class
            );
        Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> StorageReservationWindow.of(compute, null)
            );
        Assertions.assertThrows(
            IllegalArgumentException.class,
            () -> StorageReservationWindow.of(null, Mockito.mock(AbstractStorageReservationValidator.Result.class))
            );
        }
    }
