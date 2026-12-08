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

package net.ivoa.calycopis.broker.engine.entities.storage.pool.policy;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import net.ivoa.calycopis.broker.engine.entities.storage.pool.AbstractStorageResourcePoolEntity;

/**
 * A policy row attached to one storage pool.
 *
 * The entity stores the configuration. It builds a StoragePoolPolicy only when
 * a request needs a decision, so a pool with no policies pays nothing for them.
 *
 */
@Entity
@Table(
    name = "simplestoragepoolpolicies"
    )
public class SimpleStoragePoolPolicyEntity
    {
    /**
     * Protected constructor for JPA entities.
     *
     */
    protected SimpleStoragePoolPolicyEntity()
        {
        super();
        }

    /**
     * Public constructor used by the factory.
     *
     */
    public SimpleStoragePoolPolicyEntity(
        final AbstractStorageResourcePoolEntity pool,
        final SimpleStoragePoolPolicyKind kind,
        final String name,
        final Long minimumSize,
        final Long maximumSize,
        final String username,
        final Integer startHour,
        final Integer endHour
        ){
        Optional<String> error = SimpleStoragePoolPolicyValidation.validate(
            kind.name(),
            name,
            minimumSize,
            maximumSize,
            username,
            startHour,
            endHour
            );
        if (error.isPresent())
            {
            throw new IllegalArgumentException(
                error.get()
                );
            }
        this.pool = pool;
        this.kind = kind;
        this.name = name.trim();
        this.minimumSize = minimumSize;
        this.maximumSize = maximumSize;
        this.username = username;
        this.startHour = startHour;
        this.endHour = endHour;
        this.created = Instant.now();
        }

    @Id
    @GeneratedValue
    private UUID uuid;

    public UUID getUuid()
        {
        return this.uuid;
        }

    @ManyToOne(
        fetch = FetchType.LAZY,
        optional = false
        )
    @JoinColumn(
        name = "pool_uuid",
        referencedColumnName = "uuid",
        nullable = false
        )
    private AbstractStorageResourcePoolEntity pool;

    public AbstractStorageResourcePoolEntity getPool()
        {
        return this.pool;
        }

    public void setPool(final AbstractStorageResourcePoolEntity pool)
        {
        this.pool = pool;
        }

    @Enumerated(EnumType.STRING)
    @Column(
        name = "kind",
        nullable = false
        )
    private SimpleStoragePoolPolicyKind kind;

    public SimpleStoragePoolPolicyKind getKind()
        {
        return this.kind;
        }

    @Column(
        name = "name",
        nullable = false
        )
    private String name;

    public String getName()
        {
        return this.name;
        }

    @Column(name = "minimum_size")
    private Long minimumSize;

    public Long getMinimumSize()
        {
        return this.minimumSize;
        }

    @Column(name = "maximum_size")
    private Long maximumSize;

    public Long getMaximumSize()
        {
        return this.maximumSize;
        }

    @Column(name = "username")
    private String username;

    public String getUsername()
        {
        return this.username;
        }

    @Column(name = "start_hour")
    private Integer startHour;

    public Integer getStartHour()
        {
        return this.startHour;
        }

    @Column(name = "end_hour")
    private Integer endHour;

    public Integer getEndHour()
        {
        return this.endHour;
        }

    @Column(
        name = "created",
        nullable = false
        )
    private Instant created;

    public Instant getCreated()
        {
        return this.created;
        }

    /**
     * Change this policy in place, after validating the new configuration.
     *
     */
    public void update(
        final SimpleStoragePoolPolicyKind kind,
        final String name,
        final Long minimumSize,
        final Long maximumSize,
        final String username,
        final Integer startHour,
        final Integer endHour
        ){
        Optional<String> error = SimpleStoragePoolPolicyValidation.validate(
            kind.name(),
            name,
            minimumSize,
            maximumSize,
            username,
            startHour,
            endHour
            );
        if (error.isPresent())
            {
            throw new IllegalArgumentException(
                error.get()
                );
            }
        this.kind = kind;
        this.name = name.trim();
        this.minimumSize = minimumSize;
        this.maximumSize = maximumSize;
        this.username = username;
        this.startHour = startHour;
        this.endHour = endHour;
        }

    /**
     * Build the runtime policy this row describes.
     *
     */
    public StoragePoolPolicy makePolicy()
        {
        switch (this.kind)
            {
            case SIZE_FLOOR:
                return new SizeFloorPolicy(
                    this.name,
                    this.minimumSize.longValue()
                    );
            case SIZE_CEILING:
                return new SizeCeilingPolicy(
                    this.name,
                    this.maximumSize.longValue()
                    );
            case OWNER:
                return new OwnerPolicy(
                    this.name,
                    this.username
                    );
            case TIME_WINDOW:
                return new TimeWindowPolicy(
                    this.name,
                    this.startHour.intValue(),
                    this.endHour.intValue()
                    );
            default:
                throw new IllegalStateException(
                    "Unknown storage pool policy kind [" + this.kind + "]."
                    );
            }
        }
    }
