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
 *       "value": 40,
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

package net.ivoa.calycopis.broker.engine.entities.storage.simple.docker.volume;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.command.CreateVolumeResponse;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.extern.slf4j.Slf4j;
import net.ivoa.calycopis.broker.engine.entities.component.LifecycleComponent;
import net.ivoa.calycopis.broker.engine.entities.session.simple.SimpleExecutionSessionEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageLinker;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationValidator;
import net.ivoa.calycopis.broker.engine.entities.storage.simple.SimpleStorageReservationEntity;
import net.ivoa.calycopis.broker.engine.functional.booking.storage.simple.SimpleStorageOffer;
import net.ivoa.calycopis.broker.engine.entities.storage.simple.docker.DockerStorageLinker;
import net.ivoa.calycopis.broker.engine.functional.platform.Platform;
import net.ivoa.calycopis.broker.engine.functional.platform.docker.DockerClientFactory;
import net.ivoa.calycopis.broker.engine.functional.platform.docker.DockerPlatform;
import net.ivoa.calycopis.broker.engine.functional.processing.action.ProcessingAction;
import net.ivoa.calycopis.broker.engine.functional.processing.component.ComponentProcessingActionBase;
import net.ivoa.calycopis.openapi.spring.model.IvoaLifecyclePhase;

/**
 * 
 */
@Slf4j
@Entity
@Table(
    name = "dockervolumemountstoragereservations"
    )
@DiscriminatorValue(
    value="uri:docker-volume-storage"
    )
public class DockerVolumeMountStorageReservationEntity
extends SimpleStorageReservationEntity
implements DockerVolumeMountStorageReservation
    {

    /**
     * 
     */
    public DockerVolumeMountStorageReservationEntity()
        {
        super();
        }

    /**
     * 
     */
    public DockerVolumeMountStorageReservationEntity(
        final SimpleExecutionSessionEntity session,
        final AbstractStorageReservationValidator.Result result
        ){
        super(
            session,
            result
            );
        }

    /**
     * Constructor used when building from a storage offer.
     *
     */
    public DockerVolumeMountStorageReservationEntity(
        final SimpleExecutionSessionEntity session,
        final AbstractStorageReservationValidator.Result result,
        final SimpleStorageOffer offer
        ){
        super(
            session,
            result,
            offer
            );
        }

    @Column(name = "volumeident")
    private String volumeIdent;
    @Override
    public String getMountPath()
        {
        return this.volumeIdent;
        }

    @Override
    public void link(final AbstractStorageLinker linker)
        {
        log.debug(
            "Link request for storage volume [{}][{}]",
            this.getUuid(),
            this.getClass().getSimpleName()
            );
        if (linker instanceof DockerStorageLinker)
            {
            DockerStorageLinker dockerLinker = (DockerStorageLinker) linker;
            log.debug(
                "Linking volume ID [{}] for storage volume [{}][{}]",
                this.volumeIdent,
                this.getUuid(),
                this.getClass().getSimpleName()
                );
            dockerLinker.setSourcePath(
                this.volumeIdent
                );
            }
        else {
            log.error(
                "Unexpected linker class [{}] storage volume [{}][{}]",
                linker.getClass().getSimpleName(),
                this.getUuid(),
                this.getClass().getSimpleName()
                );
            }
        }

    @Override
    protected ProcessingAction makePrepareAction(
        final Platform platform
        ){
        log.debug(
            "makePrepareAction for storage volume [{}][{}]",
            this.getUuid(),
            this.getClass().getSimpleName()
            );
        final String storageUuid  = this.getUuid().toString();
        final String storageClass = this.getClass().getSimpleName();

        final DockerClientFactory clientFactory;
        if (platform instanceof DockerPlatform)
            {
            clientFactory = ((DockerPlatform) platform).getDockerClientFactory();
            }
        else {
            log.error(
                "Unexpected platform type [{}] for storage volume [{}][{}]",
                platform.getClass().getSimpleName(),
                storageUuid,
                storageClass
                );
            return ProcessingAction.NO_ACTION;
            }

        return new ComponentProcessingActionBase(this)
            {
            private String createdVolumeName;

            @Override
            public void preProcess(final LifecycleComponent component)
                {
                log.debug(
                    "Pre-processing prepare action for storage volume [{}][{}]",
                    this.getComponentUuid(),
                    this.getComponentClassName()
                    );
                }

            @Override
            public void process()
                {
                log.debug(
                    "Processing prepare action for storage volume [{}][{}]",
                    this.getComponentUuid(),
                    this.getComponentClassName()
                    );
                try {
                    DockerClient dockerClient = clientFactory.getDockerClient();
                    if (dockerClient == null)
                        {
                        log.error(
                            "Unable to create Docker client for storage volume [{}]",
                            storageUuid
                            );
                        this.setNextPhase(
                            IvoaLifecyclePhase.FAILED
                            );
                        return;
                        }
                    CreateVolumeResponse volume = dockerClient.createVolumeCmd().exec();
                    this.createdVolumeName = volume.getName();
                    log.debug(
                        "Created volume [{}] for storage volume [{}][{}]",
                        this.createdVolumeName,
                        storageUuid,
                        storageClass
                        );
                    this.setNextPhase(
                        IvoaLifecyclePhase.AVAILABLE
                        );
                    }
                catch (Exception ouch)
                    {
                    log.error(
                        "Failed to create volume for storage volume [{}][{}] [{}][{}]",
                        storageUuid,
                        storageClass,
                        ouch.getClass().getSimpleName(),
                        ouch.getMessage()
                        );
                    this.setNextPhase(
                        IvoaLifecyclePhase.FAILED
                        );
                    }
                }

            @Override
            public void postProcess(final LifecycleComponent component)
                {
                log.debug(
                    "Post-processing prepare action for storage volume [{}][{}]",
                    this.getComponentUuid(),
                    this.getComponentClassName()
                    );
                
                if (this.getNextPhase() == IvoaLifecyclePhase.FAILED)
                    {
                    component.addError(
                        "uri:docker-volume-create-failed",
                        "Failed to create Docker volume, see logs for details"
                        );
                    }
                else if (component instanceof DockerVolumeMountStorageReservationEntity)
                    {
                    ((DockerVolumeMountStorageReservationEntity) component).volumeIdent = this.createdVolumeName;
                    log.debug(
                        "Saved volume ident [{}] for storage volume [{}]",
                        this.createdVolumeName,
                        storageUuid
                        );
                    }
                component.setPhase(
                    this.getNextPhase()
                    );
                }
            };
        }

    @Override
    protected ProcessingAction makeMonitorAction(Platform platform)
        {
        log.debug(
            "makeMonitorAction for storage volume [{}][{}]",
            this.getUuid(),
            this.getClass().getSimpleName()
            );
        // As long as the volume still exists, we are good.
        return ProcessingAction.NO_ACTION;
        }
    
    @Override
    public ProcessingAction makeReleaseAction(
        final Platform platform
        ){
        log.debug(
            "makeReleaseAction for storage volume [{}][{}]",
            this.getUuid(),
            this.getClass().getSimpleName()
            );
        
        final String storageUuid = this.getUuid().toString();
        final String storageClass = this.getClass().getSimpleName();
        final String volumeName = this.volumeIdent;
        
        final DockerClientFactory clientFactory;
        if (platform instanceof DockerPlatform)
            {
            clientFactory = ((DockerPlatform) platform).getDockerClientFactory();
            }
        else {
            log.error(
                "Unexpected platform type [{}] for storage volume [{}][{}]",
                platform.getClass().getSimpleName(),
                storageUuid,
                storageClass
                );
            return ProcessingAction.NO_ACTION;
            }

        return new ComponentProcessingActionBase(this)
            {
            @Override
            public void preProcess(final LifecycleComponent component)
                {
                log.debug(
                    "Pre-processing release action for storage volume [{}][{}]",
                    this.getComponentUuid(),
                    this.getComponentClassName()
                    );
                }

            @Override
            public void process()
                {
                log.debug(
                    "Processing release action for storage volume [{}][{}]",
                    this.getComponentUuid(),
                    this.getComponentClassName()
                    );
                if (volumeName == null || volumeName.isEmpty())
                    {
                    log.error(
                        "Missing volume ID for storage volume [{}][{}]",
                        storageUuid,
                        storageClass
                        );
                    this.setNextPhase(
                        IvoaLifecyclePhase.FAILED
                        );
                    return;
                    }
                log.debug(
                    "Removing volume [{}] for storage volume [{}][{}]",
                    volumeName,
                    storageUuid,
                    storageClass
                    );
                try {
                    DockerClient dockerClient = clientFactory.getDockerClient();
                    if (dockerClient != null)
                        {
                        dockerClient.removeVolumeCmd(volumeName).exec();
                        log.debug(
                            "Removed volume [{}] for storage volume [{}][{}]",
                            volumeName,
                            storageUuid,
                            storageClass
                            );
                        this.setNextPhase(
                            IvoaLifecyclePhase.COMPLETED
                            );
                        }
                    else {
                        log.error(
                            "Unable to remove volume [{}] for storage volume [{}][{}], dockerClient is [null]",
                            volumeName,
                            storageUuid,
                            storageClass
                            );
                        this.setNextPhase(
                            IvoaLifecyclePhase.FAILED
                            );
                        }
                    }
                catch (Exception ouch)
                    {
                    log.warn(
                        "Failed to remove volume [{}] for storage [{}][{}], exception [{}][{}]",
                        volumeName,
                        storageUuid,
                        storageClass,
                        ouch.getClass().getSimpleName(),
                        ouch.getMessage()
                        );
                    this.setNextPhase(
                        IvoaLifecyclePhase.FAILED
                        );
                    }
                }

            @Override
            public void postProcess(final LifecycleComponent component)
                {
                log.debug(
                    "Post-processing release action for storage volume [{}][{}]",
                    this.getComponentUuid(),
                    this.getComponentClassName()
                    );
                component.setPhase(
                    this.getNextPhase()
                    );
                }
            };
        }
    }
