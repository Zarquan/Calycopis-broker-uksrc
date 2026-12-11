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

package net.ivoa.calycopis.broker.engine.entities.pool.allocation;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;

import net.ivoa.calycopis.broker.engine.entities.component.ComponentEntity;

/**
 * Shared start/end columns for compute and storage allocations.
 *
 * The concrete allocation keeps its typed pool relation and its dimension
 * columns. This mapped superclass shares only the window.
 *
 */
@MappedSuperclass
public abstract class AbstractResourceAllocationEntity
extends ComponentEntity
implements AbstractResourceAllocation
    {

    protected AbstractResourceAllocationEntity()
        {
        super();
        }

    protected AbstractResourceAllocationEntity(
        final Instant start,
        final Instant end
        ){
        super(
            null,
            null,
            Instant.now(),
            null
            );
        this.setWindow(
            start,
            end
            );
        }

    @Column(
        name = "startseconds",
        nullable = false
        )
    private long startseconds;

    @Override
    public Instant getStart()
        {
        return Instant.ofEpochSecond(
            this.startseconds
            );
        }

    @Column(
        name = "endseconds",
        nullable = true
        )
    private Long endseconds;

    @Override
    public Instant getEnd()
        {
        if (this.endseconds == null)
            {
            return null;
            }
        else {
            return Instant.ofEpochSecond(
                this.endseconds.longValue()
                );
            }
        }

    /**
     * Validate and store the allocation window.
     *
     */
    protected void setWindow(
        final Instant start,
        final Instant end
        ){
        if (start == null)
            {
            throw new IllegalArgumentException(
                "A resource allocation needs a start instant."
                );
            }
        if (end != null && !end.isAfter(start))
            {
            throw new IllegalArgumentException(
                "A resource allocation must end after it starts."
                );
            }
        this.startseconds = start.getEpochSecond();
        if (end == null)
            {
            this.endseconds = null;
            }
        else {
            this.endseconds = end.getEpochSecond();
            }
        }
    }
