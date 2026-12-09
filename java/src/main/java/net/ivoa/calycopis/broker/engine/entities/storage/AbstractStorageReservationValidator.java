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
 *     "timestamp": "2026-02-17T13:20:00",
 *     "name": "Cursor CLI",
 *     "version": "2026.02.13-41ac335",
 *     "model": "Claude 4.6 Opus (Thinking)",
 *     "contribution": {
 *       "value": 1,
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

package net.ivoa.calycopis.broker.engine.entities.storage;

import java.util.ArrayList;
import java.util.List;

import lombok.extern.slf4j.Slf4j;
import net.ivoa.calycopis.broker.engine.entities.data.AbstractDataResourceValidator;
import net.ivoa.calycopis.broker.engine.entities.session.simple.SimpleExecutionSessionEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.AbstractStorageResourcePoolEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.StorageClass;
import net.ivoa.calycopis.broker.engine.functional.booking.storage.simple.SimpleStorageOffer;
import net.ivoa.calycopis.broker.engine.functional.validator.Validator;
import net.ivoa.calycopis.openapi.spring.model.IvoaAbstractStorageResource;

/**
 * Public interface for AbstractStorageReservation Validators.
 * 
 */
public interface AbstractStorageReservationValidator
extends Validator<IvoaAbstractStorageResource, AbstractStorageReservationEntity>
    {

    /**
     * Public interface for a validator result.
     * 
     */
    public interface Result
    extends Validator.Result<IvoaAbstractStorageResource, AbstractStorageReservationEntity>
        {

        /**
         * Add a data resource validation result.
         * 
         */
        public void addDataResourceResult(final AbstractDataResourceValidator.Result result);
        
        /**
         * Get a List of the validated data resources associated with this storage resource.
         * 
         */
        public List<AbstractDataResourceValidator.Result> getDataResourceResults();

        /**
         * Get the storage class this result was validated for.
         *
         */
        public StorageClass getStorageClass();

        /**
         * Set the storage class this result was validated for.
         *
         */
        public void setStorageClass(final StorageClass storageClass);

        /**
         * Get the storage pool this result will be built under.
         *
         */
        public AbstractStorageResourcePoolEntity getPool();

        /**
         * Set the storage pool this result will be built under.
         *
         */
        public void setPool(final AbstractStorageResourcePoolEntity pool);

        /**
         * Build an entity from this result and a storage offer.
         *
         */
        default AbstractStorageReservationEntity build(
            final SimpleExecutionSessionEntity session,
            final SimpleStorageOffer offer
            ){
            throw new UnsupportedOperationException(
                "Storage result does not support offer-based building"
                );
            }

        }

    /**
     * Bean implementation of a validator result.
     * 
     */
    @Slf4j
    public static class ResultBean
    extends Validator.ResultBean<IvoaAbstractStorageResource, AbstractStorageReservationEntity>
    implements Result
        {
        /**
         * Protected constructor with just a ResultEnum.
         * Used to respond to a failed validation, where we don't have an object to return.
         * 
         */
        public ResultBean(final ResultEnum result)
            {
            super(result);
            }

        /**
         * Protected constructor with a ResultEnum and IvoaAbstractDataResource.
         * 
         */
        protected ResultBean(
            final ResultEnum result,
            final IvoaAbstractStorageResource object
            ){
            super(
                result,
                object,
                object.getMeta()
                );
            }
        
        private List<AbstractDataResourceValidator.Result> dataResourceResults = new ArrayList<AbstractDataResourceValidator.Result>();
        @Override
        public void addDataResourceResult(AbstractDataResourceValidator.Result result)
            {
            this.dataResourceResults.add(
                result
                );
            }
        @Override
        public List<AbstractDataResourceValidator.Result> getDataResourceResults()
            {
            return this.dataResourceResults;
            }

        private StorageClass storageClass = StorageClass.DEFAULT;
        @Override
        public StorageClass getStorageClass()
            {
            return this.storageClass;
            }
        @Override
        public void setStorageClass(final StorageClass storageClass)
            {
            this.storageClass = storageClass;
            }

        private AbstractStorageResourcePoolEntity pool = null;
        @Override
        public AbstractStorageResourcePoolEntity getPool()
            {
            return this.pool;
            }
        @Override
        public void setPool(final AbstractStorageResourcePoolEntity pool)
            {
            this.pool = pool;
            }
        }   
    }
