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
 *     "timestamp": "2026-11-19T17:33:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.0-rc.2",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 25,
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
 *     },
 *     {
 *     "interval": "2026-12-09T15:48:00/2026-12-09T15:50:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.2-rc.5",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 1,
 *       "units": "%"
 *       }
 *     }]
 *
 */

package net.ivoa.calycopis.broker.engine.entities.data.simple.docker.link;

import java.util.Map;
import java.util.UUID;

import lombok.extern.slf4j.Slf4j;
import net.ivoa.calycopis.broker.engine.entities.data.simple.docker.file.DockerSimpleDataFileResourceValidatorImpl;
import net.ivoa.calycopis.broker.engine.entities.offerset.OfferSetRequestParserContext;
import net.ivoa.calycopis.broker.engine.entities.session.simple.SimpleExecutionSessionEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationValidator;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationValidator.Result;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationValidator.ResultBean;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;
import net.ivoa.calycopis.broker.engine.entities.storage.simple.SimpleStorageReservation;
import net.ivoa.calycopis.broker.engine.entities.storage.simple.docker.bind.DockerBindMountStorageReservationEntityFactory;
import net.ivoa.calycopis.broker.engine.entities.storage.simple.docker.volume.DockerVolumeMountStorageReservationEntityFactory;
import net.ivoa.calycopis.broker.engine.functional.booking.storage.simple.SimpleStorageOffer;
import net.ivoa.calycopis.broker.engine.functional.factory.FactoryBaseImpl;
import net.ivoa.calycopis.broker.engine.functional.validator.Validator;
import net.ivoa.calycopis.broker.engine.functional.validator.Validator.ResultEnum;
import net.ivoa.calycopis.openapi.spring.model.IvoaAbstractDataResource;
import net.ivoa.calycopis.openapi.spring.model.IvoaAbstractStorageResource;
import net.ivoa.calycopis.openapi.spring.model.IvoaComponentMetadata;
import net.ivoa.calycopis.openapi.spring.model.IvoaSimpleDataResource;

/**
 * 
 */
@Slf4j
public class DockerDataStorageLinkerImpl
extends FactoryBaseImpl
implements DockerDataStorageLinker
    {

    private final DockerBindMountStorageReservationEntityFactory   bindMountFactory;
    private final DockerVolumeMountStorageReservationEntityFactory volumeMountFactory;
    
    /**
     * Public constructor, used by our Platform.
     * 
     */
    public DockerDataStorageLinkerImpl(
        final DockerBindMountStorageReservationEntityFactory   bindMountFactory,
        final DockerVolumeMountStorageReservationEntityFactory volumeMountFactory
        ){
        super();
        this.bindMountFactory   = bindMountFactory;
        this.volumeMountFactory = volumeMountFactory;
        }

    @Override
    public AbstractStorageReservationValidator.Result linkStorage(
        final IvoaAbstractDataResource requested,
        final IvoaAbstractDataResource validated,
        final OfferSetRequestParserContext context
        ){
        
        // Check the resource isn't already linked to a storage resource.
        // There might be some cases where this is valid, but we don't support them yet.
        if (validated.getStorage() != null)
            {
            log.warn(
                "Data resource [{}] is already linked to storage resource [{}]",
                validated.getMeta().getUuid(),
                validated.getStorage()
                );
            context.addError(
                "uri:invalid-data",
                "Data resource [${uuid}] is already linked to storage resource [${storageUuid}]",
                Map.of(
                    "uuid", validated.getMeta().getUuid(),
                    "storageUuid", validated.getStorage()
                    )
                );
            return new ResultBean(ResultEnum.FAILED);
            }
        
        if ((requested instanceof IvoaSimpleDataResource) && (validated instanceof IvoaSimpleDataResource))
            {
            return linkSimple(
                (IvoaSimpleDataResource)requested,
                (IvoaSimpleDataResource)validated,
                context
                );
            }
        else {
            log.warn(
                "Unexpected data resource class [{}][{}]",
                requested.getClass().getSimpleName(),
                validated.getClass().getSimpleName()
                );
            context.addError(
                "uri:invalid-data",
                "Unexpected data resource class [${requested}][${validated}]",
                Map.of(
                    "requested", requested.getClass().getSimpleName(),
                    "validated", validated.getClass().getSimpleName()                        
                    )
                );
            return new ResultBean(ResultEnum.FAILED);
            }
        }
    
    protected AbstractStorageReservationValidator.Result linkSimple(
        final IvoaSimpleDataResource requested,
        final IvoaSimpleDataResource validated,
        final OfferSetRequestParserContext context
        ){

        //
        // Use the validated location, which carries the trimmed value.
        String location = validated.getLocation();

        if ((location == null) || location.isBlank())
            {
            log.warn(
                "Missing location for data resource [{}]",
                requested.getMeta().getUuid()
                );
            context.addError(
                "uri:invalid-data",
                "Missing location [${location}] for data resource [${uuid}]",
                Map.of(
                    "location", String.valueOf(location),
                    "uuid", requested.getMeta().getUuid()
                    )
                );
            return new ResultBean(ResultEnum.FAILED);
            }

        else if (location.startsWith("file://"))
            {
            if (! DockerSimpleDataFileResourceValidatorImpl.isUsableFileLocation(location))
                {
                log.error(
                    "Invalid file location [{}] for data resource [{}]",
                    location,
                    requested.getMeta().getUuid()
                    );
                context.addError(
                    "uri:invalid-data",
                    "Invalid file location [${location}] for data resource [${uuid}]",
                    Map.of(
                        "location", location,
                        "uuid", requested.getMeta().getUuid()
                        )
                    );
                return new ResultBean(ResultEnum.FAILED);
                }
            return linkBindMount(
                requested,
                validated,
                context
                );
            }
        
        else if ((location.startsWith("http://")) || (location.startsWith("https://")))
            {
            return linkVolumeMount(
                requested,
                validated,
                context
                );
            }

        else {
            log.error(
                "Unsupported URL protocol [{}] for data resource [{}]",
                location,
                requested.getMeta().getUuid()
                );
            context.addError(
                "uri:invalid-data",
                "Unsupported location [${location}] for data resource [${uuid}]",
                Map.of(
                    "location", location,
                    "uuid", requested.getMeta().getUuid()
                    )
                );
            return new ResultBean(ResultEnum.FAILED);
            }
        }
    
    protected AbstractStorageReservationValidator.Result linkBindMount(
        final IvoaSimpleDataResource requested,
        final IvoaSimpleDataResource validated,
        final OfferSetRequestParserContext context
        ){

        IvoaAbstractStorageResource template = new IvoaAbstractStorageResource()
            .kind(SimpleStorageReservation.KIND_DISCRIMINATOR)
            .meta(
                new IvoaComponentMetadata()
                .name("BindMount")
                .description("Bind mount storage for data resource [" + validated.getMeta().getUuid() + "]")
                .uuid(UUID.randomUUID())
                );
        
        AbstractStorageReservationValidator.Result result = new AbstractStorageReservationValidator.ResultBean(
            Validator.ResultEnum.ACCEPTED,
            template
            ){
            @Override
            public AbstractStorageReservationEntity build(final SimpleExecutionSessionEntity session)
                {
                this.entity = DockerDataStorageLinkerImpl.this.bindMountFactory.create(
                    session,
                    this,
                    validated.getLocation()
                    );
                return this.entity;
                }

            @Override
            public AbstractStorageReservationEntity build(
                final SimpleExecutionSessionEntity session,
                final SimpleStorageOffer offer
                ){
                this.entity = DockerDataStorageLinkerImpl.this.bindMountFactory.create(
                    session,
                    this,
                    offer,
                    validated.getLocation()
                    );
                return this.entity;
                }
    
            @Override
            public Long getPrepareDuration()    
                {
                return 0L;
                }

            @Override
            public Long getReleaseDuration()    
                {
                return 0L;
                }
            };
        result.setStorageClass(
            StorageClass.BIND
            );
                
        context.addStorageValidatorResult(  
            result
            );
        return result ;
        
        }

    protected Result linkVolumeMount(
        final IvoaSimpleDataResource requested,
        final IvoaSimpleDataResource validated,
        final OfferSetRequestParserContext context
        ){
        
        IvoaAbstractStorageResource template = new IvoaAbstractStorageResource()
            .kind(SimpleStorageReservation.KIND_DISCRIMINATOR)
            .meta(
                new IvoaComponentMetadata()
                .name("VolumeMount")
                .description("Volume mount storage for data resource [" + validated.getMeta().getUuid() + "]")
                .uuid(UUID.randomUUID())
                );
        
        log.debug(
            "Linking data resource [{}] to storage resource [{}]",
            validated,
            template
            );
        
        AbstractStorageReservationValidator.Result result = new AbstractStorageReservationValidator.ResultBean(
            Validator.ResultEnum.ACCEPTED,
            template
            ){
            @Override
            public AbstractStorageReservationEntity build(final SimpleExecutionSessionEntity session)
                {
                log.debug(
                    "Building storage resource [{}]",
                    this.getObject()
                    );
                this.entity = DockerDataStorageLinkerImpl.this.volumeMountFactory.create(
                    session,
                    this
                    );
                return this.entity;
                }

            @Override
            public AbstractStorageReservationEntity build(
                final SimpleExecutionSessionEntity session,
                final SimpleStorageOffer offer
                ){
                this.entity = DockerDataStorageLinkerImpl.this.volumeMountFactory.create(
                    session,
                    this,
                    offer
                    );
                return this.entity;
                }
    
            @Override
            public Long getPrepareDuration()    
                {
                return 0L;
                }

            @Override
            public Long getReleaseDuration()    
                {
                return 0L;
                }
            };
        result.setStorageClass(
            StorageClass.VOLUME
            );
                
        context.addStorageValidatorResult(  
            result
            );
        return result ;
        }
    }
