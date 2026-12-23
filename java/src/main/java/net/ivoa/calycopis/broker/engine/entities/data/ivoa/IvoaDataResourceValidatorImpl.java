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
 *     "timestamp": "2026-02-14T15:30:00",
 *     "name": "Cursor CLI",
 *     "version": "2026.02.13-41ac335",
 *     "model": "Claude 4.6 Opus (Thinking)",
 *     "contribution": {
 *       "value": 10,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "timestamp": "2026-02-17T07:10:00",
 *     "name": "Cursor CLI",
 *     "version": "2026.02.13-41ac335",
 *     "model": "Claude 4.6 Opus (Thinking)",
 *     "contribution": {
 *       "value": 3,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "timestamp": "2026-02-17T13:20:00",
 *     "name": "Cursor CLI",
 *     "version": "2026.02.13-41ac335",
 *     "model": "Claude 4.6 Opus (Thinking)",
 *     "contribution": {
 *       "value": 3,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-12-23T09:52:17/2026-12-23T10:28:27",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.2-rc.5",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 7,
 *       "units": "%"
 *       }
 *     }
 *   ]
 *
 */
package net.ivoa.calycopis.broker.engine.entities.data.ivoa;

import java.net.URI;

import lombok.extern.slf4j.Slf4j;
import net.ivoa.calycopis.broker.engine.entities.data.AbstractDataResourceEntity;
import net.ivoa.calycopis.broker.engine.entities.data.AbstractDataResourceValidator;
import net.ivoa.calycopis.broker.engine.entities.data.AbstractDataResourceValidatorImpl;
import net.ivoa.calycopis.broker.engine.entities.data.AbstractDataStorageLinker;
import net.ivoa.calycopis.broker.engine.entities.offerset.OfferSetRequestParserContext;
import net.ivoa.calycopis.broker.engine.entities.session.simple.SimpleExecutionSessionEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.AbstractStorageReservationValidator;
import net.ivoa.calycopis.broker.engine.functional.validator.Validator;
import net.ivoa.calycopis.broker.engine.functional.validator.ValidatorTools;
import net.ivoa.calycopis.openapi.spring.model.IvoaAbstractDataResource;
import net.ivoa.calycopis.openapi.spring.model.IvoaDataLinkItem;
import net.ivoa.calycopis.openapi.spring.model.IvoaDataResourceBlock;
import net.ivoa.calycopis.openapi.spring.model.IvoaObsCoreItem;

/**
 * A Validator implementation to handle IvoaDataResources.
 *
 */
@Slf4j
public abstract class IvoaDataResourceValidatorImpl
extends AbstractDataResourceValidatorImpl
implements IvoaDataResourceValidator
    {

    /**
     * Factory for creating Entities.
     *
     */
    final IvoaDataResourceEntityFactory entityFactory;

    /**
     * Protected constructor.
     *
     */
    protected IvoaDataResourceValidatorImpl(
        final IvoaDataResourceEntityFactory entityFactory,
        final AbstractDataStorageLinker storageLinker
        ){
        super(
            storageLinker
            );
        this.entityFactory = entityFactory ;
        }

    @Override
    public AbstractDataResourceValidator.Result validateObject(
        final IvoaAbstractDataResource requested,
        final OfferSetRequestParserContext context
        ){
        log.debug("validate(IvoaAbstractDataResource)");
        log.debug("Resource [{}][{}]", requested.getMeta(), requested.getClass().getName());
        //
        // Use exact class matching rather than instanceof to prevent this
        // validator from intercepting subclass types (e.g. SkaoDataResource
        // extends the generated IvoaDataResource). Each subclass has its own validator
        // that should handle its specific type.
        if (requested.getClass()
            == net.ivoa.calycopis.openapi.spring.model.IvoaDataResource.class)
            {
            return validate(
                (net.ivoa.calycopis.openapi.spring.model.IvoaDataResource)
                    requested,
                context
                );
            }
        return new AbstractDataResourceValidator.ResultBean(
            ResultEnum.CONTINUE
            );
        }

    public AbstractDataResourceValidator.Result validate(
        final net.ivoa.calycopis.openapi.spring.model.IvoaDataResource requested,
        final OfferSetRequestParserContext context
        ){
        log.debug("validate(IvoaDataResource)");
        log.debug("Resource [{}][{}]", requested.getMeta(), requested.getClass().getName());

        boolean success = true ;

        net.ivoa.calycopis.openapi.spring.model.IvoaDataResource validated
            = new net.ivoa.calycopis.openapi.spring.model.IvoaDataResource()
            .kind(IvoaDataResource.KIND_DISCRIMINATOR)
            .meta(
                ValidatorTools.makeMeta(
                    requested.getMeta(),
                    context
                    )
                );

        success &= duplicateCheck(
            requested,
            context
            );

        AbstractStorageReservationValidator.Result storage = linkStorage(
            requested,
            validated,
            context
            );
        success &= ResultEnum.ACCEPTED.equals(storage.getEnum());
        
        //
        // Validate the IvoaDataResourceBlock.
        success &= validate(
            requested.getIvoa(),
            validated,
            context
            );
        
        //
        // Everything is good, create a validator Result.
        if (success)
            {
            AbstractDataResourceValidator.Result dataResult = new AbstractDataResourceValidator.ResultBean(
                Validator.ResultEnum.ACCEPTED,
                validated,
                storage
                ){
                @Override
                public AbstractDataResourceEntity build(final SimpleExecutionSessionEntity session)
                    {
                    this.entity = IvoaDataResourceValidatorImpl.this.entityFactory.create(
                        session,
                        storage.getEntity(),
                        this
                        );
                    return this.entity;
                    }

                @Override
                public Long getPrepareDuration()
                    {
                    return IvoaDataResourceValidatorImpl.this.getPrepareDuration(
                        validated
                        );
                    }

                @Override
                public Long getReleaseDuration()
                    {
                    return IvoaDataResourceValidatorImpl.this.getReleaseDuration(
                        validated
                        );
                    }
                };
            //
            // Add our Result to our context.
            context.addDataValidatorResult(
                dataResult
                );
            //
            // Add our Result to the StorageReservation.
            storage.addDataResourceResult(
                dataResult
                );
            return dataResult;
            }
        //
        // Something wasn't right, fail the validation.
        else {
            context.valid(false);
            return new AbstractDataResourceValidator.ResultBean( 
                ResultEnum.FAILED
                );
            }
        }

    public boolean validate(
        final IvoaDataResourceBlock requested,
        final net.ivoa.calycopis.openapi.spring.model.IvoaDataResource validated,
        final OfferSetRequestParserContext context
        ){
        boolean success = true ;
        if (requested != null)
            {
            IvoaDataResourceBlock block = new IvoaDataResourceBlock();
            validated.setIvoa(block);
            URI ivoid = requested.getIvoid();
            if (null != ivoid)
                {
                if (validateIvoid(ivoid, context))
                    {
                    block.setIvoid(
                        ivoid
                        );
                    }
                else {
                    success = false ;
                    }
                }
            else {
                context.addWarning(
                    "urn:missing-required-value",
                    "Ivoa ID (ivoid) required"
                    );
                success = false ;
                }
            
            IvoaObsCoreItem obscore = requested.getObscore();
            if (null != obscore)
                {
                // TODO process the ObsCore data.
                block.setObscore(obscore);
                }

            IvoaDataLinkItem datalink = requested.getDatalink();
            if (null != datalink)
                {
                // TODO process the DataLink data.
                block.setDatalink(datalink);
                }
            }
        else {
            context.addWarning(
                "urn:missing-required-value",
                "Ivoa metadata required"
                );
            success = false ;
            }
        return success ;
        }
    
    /**
     * Apply platform specific validation rules to the ivoid.
     * 
     */
    protected abstract boolean validateIvoid(final URI ivoid, final OfferSetRequestParserContext context);

    /**
     * Get the prepare duration for a resource.
     * 
     */
    protected abstract Long getPrepareDuration(final net.ivoa.calycopis.openapi.spring.model.IvoaDataResource validated);

    /**
     * Get the release duration for a resource.
     * 
     */
    protected abstract Long getReleaseDuration(final net.ivoa.calycopis.openapi.spring.model.IvoaDataResource validated);
    
    }
