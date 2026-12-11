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

import net.ivoa.calycopis.broker.engine.entities.component.LifecycleComponent;

/**
 * The 60-second block grid shared by booking and allocation guards.
 *
 */
public final class BookingBlockGrid
    {

    public static final long BLOCK_STEP_SECONDS = 60L;

    private BookingBlockGrid()
        {
        }

    public static long floorBlock(final long seconds)
        {
        return Math.floorDiv(
            seconds,
            BLOCK_STEP_SECONDS
            );
        }

    public static long ceilBlock(final long seconds)
        {
        return Math.floorDiv(
            seconds + BLOCK_STEP_SECONDS - 1,
            BLOCK_STEP_SECONDS
            );
        }

    public static long reservationStartBlock(final LifecycleComponent component)
        {
        long start = Math.min(
            Math.min(
                component.getPrepareStartInstantSeconds(),
                component.getAvailableStartInstantSeconds()
                ),
            component.getReleaseStartInstantSeconds()
            );
        return floorBlock(
            start
            );
        }

    public static long reservationEndBlock(final LifecycleComponent component)
        {
        long end = Math.max(
            Math.max(
                component.getPrepareStartInstantSeconds() + component.getPrepareDurationSeconds(),
                component.getAvailableStartInstantSeconds()
                    + component.getAvailableStartDurationSeconds()
                    + component.getAvailableDurationSeconds()
                ),
            component.getReleaseStartInstantSeconds() + component.getReleaseDurationSeconds()
            );
        return ceilBlock(
            end
            );
        }

    public static boolean allocationCovers(
        final long allocationStartSeconds,
        final Long allocationEndSeconds,
        final long block
        ){
        if (floorBlock(allocationStartSeconds) > block)
            {
            return false;
            }
        if (allocationEndSeconds == null)
            {
            return true;
            }
        return ceilBlock(allocationEndSeconds.longValue()) > block;
        }
    }
