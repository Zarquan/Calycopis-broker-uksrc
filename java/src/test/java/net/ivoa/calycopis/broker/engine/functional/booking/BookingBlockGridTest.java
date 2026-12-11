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
 *     "interval": "2026-12-11T13:00:00/2026-12-11T18:00:00",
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

package net.ivoa.calycopis.broker.engine.functional.booking;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import net.ivoa.calycopis.broker.engine.entities.component.LifecycleComponent;

/**
 * Tests for the shared booking block grid.
 *
 */
public class BookingBlockGridTest
    {

    @Test
    public void testFloorAndCeilingBlocks()
        {
        Assertions.assertEquals(
            16L,
            BookingBlockGrid.floorBlock(1000L)
            );
        Assertions.assertEquals(
            17L,
            BookingBlockGrid.ceilBlock(1000L)
            );
        Assertions.assertEquals(
            0L,
            BookingBlockGrid.floorBlock(0L)
            );
        Assertions.assertEquals(
            1L,
            BookingBlockGrid.ceilBlock(1L)
            );
        }

    @Test
    public void testReservationHull()
        {
        LifecycleComponent component = Mockito.mock(
            LifecycleComponent.class
            );
        Mockito.when(
            component.getPrepareStartInstantSeconds()
            ).thenReturn(1000L);
        Mockito.when(
            component.getPrepareDurationSeconds()
            ).thenReturn(100L);
        Mockito.when(
            component.getAvailableStartInstantSeconds()
            ).thenReturn(1100L);
        Mockito.when(
            component.getAvailableStartDurationSeconds()
            ).thenReturn(0L);
        Mockito.when(
            component.getAvailableDurationSeconds()
            ).thenReturn(200L);
        Mockito.when(
            component.getReleaseStartInstantSeconds()
            ).thenReturn(1300L);
        Mockito.when(
            component.getReleaseDurationSeconds()
            ).thenReturn(50L);

        Assertions.assertEquals(
            16L,
            BookingBlockGrid.reservationStartBlock(component)
            );
        Assertions.assertEquals(
            23L,
            BookingBlockGrid.reservationEndBlock(component)
            );
        Assertions.assertTrue(
            BookingBlockGrid.allocationCovers(
                0L,
                null,
                22L
                )
            );
        Assertions.assertFalse(
            BookingBlockGrid.allocationCovers(
                0L,
                1200L,
                22L
                )
            );
        }
    }
