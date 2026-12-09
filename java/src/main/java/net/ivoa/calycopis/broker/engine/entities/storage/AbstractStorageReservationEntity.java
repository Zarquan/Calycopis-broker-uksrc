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
 *     "timestamp": "2026-04-14T17:00:00",
 *     "name": "Cursor CLI",
 *     "version": "2026.02.13-41ac335",
 *     "model": "Claude 4.6 Opus (Thinking)",
 *     "contribution": {
 *       "value": 5,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "timestamp": "2026-06-03T01:33:00",
 *     "name": "Cursor CLI",
 *     "version": "2026.02.13-41ac335",
 *     "model": "Claude 4.6 Opus (Thinking)",
 *     "contribution": {
 *       "value": 5,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "timestamp": "2026-06-23T14:03:00",
 *     "name": "Cursor CLI",
 *     "version": "2026.02.13-41ac335",
 *     "model": "Claude 4.6 Opus (Thinking)",
 *     "contribution": {
 *       "value": 5,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-11-16T05:14:00/2026-11-16T05:40:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.0-rc.2",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 10,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-11-27T18:30:00/2026-11-27T18:41:01",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.0-rc.2",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 14,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-12-02T05:03:36/2026-12-02T05:55:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.0-rc.2",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 10,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-12-09T06:45:00/2026-12-09T07:35:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.2-rc.5",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 10,
 *       "units": "%"
 *       }
 *     }]
 *
 */

package net.ivoa.calycopis.broker.engine.entities.storage;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.extern.slf4j.Slf4j;
import net.ivoa.calycopis.broker.engine.entities.component.LifecycleComponentEntity;
import net.ivoa.calycopis.broker.engine.entities.compute.AbstractComputeReservationEntity;
import net.ivoa.calycopis.broker.engine.entities.data.AbstractDataResourceEntity;
import net.ivoa.calycopis.broker.engine.entities.data.AbstractDataResourceValidator;
import net.ivoa.calycopis.broker.engine.entities.session.simple.SimpleExecutionSessionEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.AbstractStorageResourcePoolEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;
import net.ivoa.calycopis.broker.engine.functional.booking.storage.simple.SimpleStorageOffer;
import net.ivoa.calycopis.broker.engine.entities.volume.AbstractVolumeMountEntity;
import net.ivoa.calycopis.broker.engine.util.ListWrapper;
import net.ivoa.calycopis.broker.engine.util.URIBuilder;
import net.ivoa.calycopis.openapi.spring.model.IvoaAbstractStorageResource;
import net.ivoa.calycopis.openapi.spring.model.IvoaLifecyclePhase;

/**
 * 
 */
@Slf4j
@Entity
@Table(
    name = "abstractstoragereservations"
    )
@Inheritance(
    strategy = InheritanceType.JOINED
    )
public abstract class AbstractStorageReservationEntity
extends LifecycleComponentEntity
implements AbstractStorageReservation
    {
    
    /**
     * Protected constructor for JPA entities.
     * 
     */
    protected AbstractStorageReservationEntity()
        {
        super();
        }

    /**
     * Protected constructor used by derived classes on the direct path.
     *
     */
    protected AbstractStorageReservationEntity(
        final SimpleExecutionSessionEntity session,
        final AbstractStorageReservationValidator.Result result
        ){
        super(
            result.getMeta(),
            session.getOwner()
            );
        this.init(
            session,
            result,
            null
            );
        }

    /**
     * Protected constructor used by derived classes when building from an offer.
     *
     */
    protected AbstractStorageReservationEntity(
        final SimpleExecutionSessionEntity session,
        final AbstractStorageReservationValidator.Result result,
        final SimpleStorageOffer offer
        ){
        super(
            result.getMeta(),
            session.getOwner()
            );
        if (offer == null)
            {
            throw new IllegalArgumentException(
                "A storage offer is required"
                );
            }
        this.init(
            session,
            result,
            offer
            );
        }

    /**
     * Initialise the common reservation fields from a result and an optional
     * offer. A null offer means the direct path, where the pool has already
     * been stamped on the result.
     *
     */
    private void init(
        final SimpleExecutionSessionEntity session,
        final AbstractStorageReservationValidator.Result result,
        final SimpleStorageOffer offer
        ){
        AbstractStorageResourcePoolEntity pool;
        StorageClass storageClass;
        if (offer == null)
            {
            pool = result.getPool();
            storageClass = result.getStorageClass();
            }
        else {
            pool = offer.getPool();
            storageClass = offer.getStorageClass();
            if (storageClass != result.getStorageClass())
                {
                throw new IllegalStateException(
                    "Storage offer class [" + storageClass + "] does not match result class [" + result.getStorageClass() + "]"
                    );
                }
            }
        if (pool == null)
            {
            throw new IllegalStateException(
                "A storage reservation requires a storage pool"
                );
            }
        if (storageClass == null)
            {
            throw new IllegalStateException(
                "A storage reservation requires a storage class"
                );
            }
        if (pool.getStorageClass() != storageClass)
            {
            throw new IllegalStateException(
                "A storage reservation class [" + storageClass + "] does not match its pool class [" + pool.getStorageClass() + "]"
                );
            }
        this.pool = pool;
        this.storageClass = storageClass;

        this.session = session;
        this.session.addStorageReservation(
            this
            );

        AbstractComputeReservationEntity compute = session.getComputeReservation();
        if (compute == null)
            {
            throw new IllegalStateException(
                "A storage reservation requires a compute reservation"
                );
            }

        StorageReservationWindow window = StorageReservationWindow.of(
            compute,
            result
            );
        if (offer != null)
            {
            long offerStart = offer.getOfferStartInstant().getEpochSecond();
            long offerEnd = offer.getOfferStartInstant().plus(
                offer.getOfferDuration()
                ).getEpochSecond();
            if ((offerStart != window.getPrepareStart()) || (offerEnd != window.getReleaseEnd()))
                {
                throw new IllegalStateException(
                    "Storage offer interval [" + offerStart + ".." + offerEnd
                        + "] does not match the required window ["
                        + window.getPrepareStart() + ".." + window.getReleaseEnd() + "]"
                    );
                }
            }

        this.prepareDurationSeconds     = durationOf(
            result.getPrepareDuration()
            );
        this.prepareStartInstantSeconds = window.getPrepareStart();
        this.availableStartInstantSeconds  = window.getAvailableStart();
        this.availableStartDurationSeconds = 0L;
        this.availableDurationSeconds      = window.getAvailableEnd() - window.getAvailableStart();
        this.releaseDurationSeconds        = durationOf(
            result.getReleaseDuration()
            );
        this.releaseStartInstantSeconds    = window.getReleaseStart();
        }

    private static long durationOf(final Long duration)
        {
        if (duration == null)
            {
            return 0L;
            }
        return duration.longValue();
        }

    @JoinColumn(name = "session", referencedColumnName = "uuid", nullable = false)
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private SimpleExecutionSessionEntity session;
    @Override
    public SimpleExecutionSessionEntity getSession()
        {
        return this.session;
        }

    @JoinColumn(name = "pool", referencedColumnName = "uuid", nullable = false)
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private AbstractStorageResourcePoolEntity pool;
    @Override
    public AbstractStorageResourcePoolEntity getPool()
        {
        return this.pool;
        }

    @Enumerated(EnumType.STRING)
    @Column(name = "storageclass", nullable = false)
    private StorageClass storageClass;
    @Override
    public StorageClass getStorageClass()
        {
        return this.storageClass;
        }

    @OneToMany(
        mappedBy = "storage",
        fetch = FetchType.LAZY,
        cascade = CascadeType.ALL,
        orphanRemoval = true
        )
    List<AbstractDataResourceEntity> dataresources = new ArrayList<AbstractDataResourceEntity>();

    @Override
    public List<AbstractDataResourceEntity> getDataResources()
        {
        return dataresources;
        }

    public void addDataResource(final AbstractDataResourceEntity dataResource)
        {
        dataResource.setStorage(
            this
            );
        dataresources.add(
            dataResource
            );
        }

    @OneToMany(
        mappedBy = "storageResource",
        fetch = FetchType.LAZY,
        cascade = CascadeType.ALL,
        orphanRemoval = true
        )
    List<AbstractVolumeMountEntity> volumeMounts = new ArrayList<AbstractVolumeMountEntity>();

    @Override
    public List<AbstractVolumeMountEntity> getVolumeMounts()
        {
        return volumeMounts;
        }

    public void addVolumeMount(final AbstractVolumeMountEntity volume)
        {
        volume.setStorageReservation(
            this
            );
        volumeMounts.add(
            volume
            );
        }
    
    protected IvoaLifecyclePhase checkReleaseActionRules()
        {
        //
        // Storage resources MUST wait until the compute resources linked to them have been RELEASED.
        for (AbstractVolumeMountEntity volumeMount : this.getVolumeMounts())
            {
            AbstractComputeReservationEntity computeResource = volumeMount.getComputeReservation();
            if (computeResource == null)
                {
                log.error(
                    "Storage resource [{}][{}] volume mount [{}][{}] has no compute resource reference",
                    this.getUuid(),
                    this.getClass().getSimpleName(),
                    volumeMount.getUuid(),
                    volumeMount.getClass().getSimpleName()
                    );
                return IvoaLifecyclePhase.FAILED;
                }
            else if (computeResource.getPhase().compareTo(IvoaLifecyclePhase.RELEASING) <= 0)
                {
                log.debug(
                    "Storage resource [{}][{}] waiting for compute resource [{}][{}][{}] to be RELEASED",
                    this.getUuid(),
                    this.getClass().getSimpleName(),
                    computeResource.getUuid(),
                    computeResource.getClass().getSimpleName(),
                    computeResource.getPhase()
                    );
                return IvoaLifecyclePhase.WAITING;
                }
            }
        //
        // Storage resources MUST wait until their data resources have been released.
        for (AbstractDataResourceEntity dataResource : this.getDataResources())
            {
            if (dataResource.getPhase().compareTo(IvoaLifecyclePhase.RELEASING) <= 0)
                {
                log.debug(
                    "Storage resource [{}][{}] waiting for data resource [{}][{}][{}] to be RELEASED",
                    this.getUuid(),
                    this.getClass().getSimpleName(),
                    dataResource.getUuid(),
                    dataResource.getClass().getSimpleName(),
                    dataResource.getPhase()
                    );
                return IvoaLifecyclePhase.WAITING;
                }
            }
        return IvoaLifecyclePhase.RELEASING;
        }

    public abstract IvoaAbstractStorageResource makeBean(final URIBuilder builder);
    
    protected IvoaAbstractStorageResource fillBean(final IvoaAbstractStorageResource bean)
        {
        bean.setKind(
            this.getKind()
            );
        bean.setPhase(
            this.getPhase()
            );
        bean.setSchedule(
            this.makeScheduleBean()
            );
        bean.setData(
            new ListWrapper<String, AbstractDataResourceEntity>(
                dataresources
                ){
                public String wrap(final AbstractDataResourceEntity inner)
                    {
                    return inner.getUuid().toString();
                    }
                }
            );
        bean.setCosts(
            this.getCostBeans()
            );
        bean.setMetrics(
            this.getMetricBeans()
            );
        return bean;
        }

    @Override
    public void link(AbstractStorageLinker linker)
        {
        }

    @Override
    protected URI getWebappPath()
        {
        return AbstractStorageReservation.WEBAPP_PATH;
        }

    }
