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

import java.time.Duration;
import java.time.Instant;

import org.threeten.extra.Interval;

import net.ivoa.calycopis.broker.engine.entities.compute.AbstractComputeReservationEntity;
import net.ivoa.calycopis.broker.engine.entities.data.AbstractDataResourceValidator;

/**
 * The window one storage reservation holds for a compute candidate.
 *
 * The window starts when storage preparation starts, becomes available when
 * the latest data resource can start preparing, and ends after compute release
 * and storage release. The storage booking query, the storage offer criteria
 * and the storage reservation entity all use this one calculation.
 *
 */
public final class StorageReservationWindow
    {
    private final long prepareStart;
    private final long availableStart;
    private final long availableEnd;
    private final long releaseStart;
    private final long releaseEnd;

    private StorageReservationWindow(
        final long prepareStart,
        final long availableStart,
        final long availableEnd,
        final long releaseStart,
        final long releaseEnd
        ){
        this.prepareStart = prepareStart;
        this.availableStart = availableStart;
        this.availableEnd = availableEnd;
        this.releaseStart = releaseStart;
        this.releaseEnd = releaseEnd;
        }

    /**
     * Derive the window from a compute candidate and one storage result.
     *
     */
    public static StorageReservationWindow of(
        final AbstractComputeReservationEntity compute,
        final AbstractStorageReservationValidator.Result result
        ){
        if (compute == null)
            {
            throw new IllegalArgumentException(
                "A storage reservation window requires a compute reservation"
                );
            }
        if (result == null)
            {
            throw new IllegalArgumentException(
                "A storage reservation window requires a storage result"
                );
            }
        long storagePrepare = durationOf(
            result.getPrepareDuration()
            );
        long storageRelease = durationOf(
            result.getReleaseDuration()
            );
        long dataPrepare = maxDataPrepareDuration(
            result
            );
        long availableStart = compute.getPrepareStartInstantSeconds() - dataPrepare;
        long prepareStart = availableStart - storagePrepare;
        long availableEnd = compute.getAvailableStartInstantSeconds() + compute.getAvailableDurationSeconds();
        long releaseStart = compute.getReleaseStartInstantSeconds() + compute.getReleaseDurationSeconds();
        long releaseEnd = releaseStart + storageRelease;
        return new StorageReservationWindow(
            prepareStart,
            availableStart,
            availableEnd,
            releaseStart,
            releaseEnd
            );
        }

    /**
     * The largest prepare duration among the data resources this storage serves.
     *
     */
    private static long maxDataPrepareDuration(
        final AbstractStorageReservationValidator.Result result
        ){
        long max = 0L;
        for (AbstractDataResourceValidator.Result dataResult : result.getDataResourceResults())
            {
            long duration = durationOf(
                dataResult.getPrepareDuration()
                );
            if (duration > max)
                {
                max = duration;
                }
            }
        return max;
        }

    private static long durationOf(final Long duration)
        {
        if (duration == null)
            {
            return 0L;
            }
        return duration.longValue();
        }

    public long getPrepareStart()
        {
        return this.prepareStart;
        }

    public long getAvailableStart()
        {
        return this.availableStart;
        }

    public long getAvailableEnd()
        {
        return this.availableEnd;
        }

    public long getReleaseStart()
        {
        return this.releaseStart;
        }

    public long getReleaseEnd()
        {
        return this.releaseEnd;
        }

    /**
     * The whole held window as an Interval.
     *
     */
    public Interval getInterval()
        {
        return Interval.of(
            Instant.ofEpochSecond(this.prepareStart),
            Duration.ofSeconds(this.releaseEnd - this.prepareStart)
            );
        }
    }
