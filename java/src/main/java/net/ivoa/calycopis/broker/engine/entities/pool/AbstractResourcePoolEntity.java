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

package net.ivoa.calycopis.broker.engine.entities.pool;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;

import net.ivoa.calycopis.broker.engine.entities.component.ComponentEntity;

/**
 * Shared administrator-facing columns for compute and storage pools.
 *
 * This is a mapped superclass, not a polymorphic entity root. The concrete
 * pools keep their own tables, identities and inheritance, so the schema and
 * the external API do not change.
 *
 */
@MappedSuperclass
public abstract class AbstractResourcePoolEntity
extends ComponentEntity
implements AbstractResourcePool
    {

    protected AbstractResourcePoolEntity()
        {
        super();
        }

    protected AbstractResourcePoolEntity(
        final String name,
        final String description
        ){
        this(
            name,
            description,
            0,
            true
            );
        }

    protected AbstractResourcePoolEntity(
        final String name,
        final String description,
        final int priority,
        final boolean enabled
        ){
        super(
            name,
            description,
            Instant.now(),
            null
            );
        this.priority = priority;
        this.enabled = enabled;
        }

    @Column(
        name = "priority",
        nullable = false
        )
    private int priority = 0;

    @Override
    public int getPriority()
        {
        return this.priority;
        }

    public void setPriority(final int priority)
        {
        this.priority = priority;
        }

    @Column(
        name = "enabled",
        nullable = false
        )
    private boolean enabled = true;

    @Override
    public boolean isEnabled()
        {
        return this.enabled;
        }

    public void setEnabled(final boolean enabled)
        {
        this.enabled = enabled;
        }
    }
