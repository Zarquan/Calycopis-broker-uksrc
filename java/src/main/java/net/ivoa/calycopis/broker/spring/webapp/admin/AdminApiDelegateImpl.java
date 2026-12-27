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
 *     "timestamp": "2026-12-24T06:56:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.2-rc.5",
 *     "model": "deepseek-flash",
 *     "contribution": {
 *       "value": 100,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-12-27T06:45:13/2026-12-27T07:14:23",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.2-rc.5",
 *     "model": "deepseek-flash",
 *     "contribution": {
 *       "value": 23,
 *       "units": "%"
 *       }
 *     }
 *   ]
 *
 */

package net.ivoa.calycopis.broker.spring.webapp.admin;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import net.ivoa.calycopis.broker.engine.entities.compute.allocation.simple.SimpleComputeAllocationEntity;
import net.ivoa.calycopis.broker.engine.entities.compute.pool.policy.SimpleComputePoolPolicyEntity;
import net.ivoa.calycopis.broker.engine.entities.compute.pool.simple.SimpleComputeResourcePoolEntity;
import net.ivoa.calycopis.broker.engine.entities.identity.IdentityEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.allocation.simple.SimpleStorageAllocationEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.policy.SimpleStoragePoolPolicyEntity;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.simple.SimpleStorageResourcePoolEntity;
import net.ivoa.calycopis.broker.spring.webapp.error.BrokerProblemException;
import net.ivoa.calycopis.broker.spring.webapp.error.ProblemType;
import net.ivoa.calycopis.adminapi.spring.api.AdminApiDelegate;
import net.ivoa.calycopis.adminapi.spring.model.AdminIdentity;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeAllocation;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeAllocationCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeAllocationUpdate;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputePolicy;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputePolicyCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputePool;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputePoolCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputePoolUpdate;
import net.ivoa.calycopis.adminapi.spring.model.AdminIdentityCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminProblemDetails;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageAllocation;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageAllocationCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminStorageAllocationUpdate;
import net.ivoa.calycopis.adminapi.spring.model.AdminStoragePolicy;
import net.ivoa.calycopis.adminapi.spring.model.AdminStoragePolicyCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminStoragePool;
import net.ivoa.calycopis.adminapi.spring.model.AdminStoragePoolCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminStoragePoolUpdate;
import net.ivoa.calycopis.adminapi.spring.model.AdminUpdate;

/**
 * Implements the generated admin API by adapting its models to the broker's
 * admin operation services.
 *
 */
@Service
public class AdminApiDelegateImpl
implements AdminApiDelegate
    {

    private final AdminIdentityService identityService;

    private final ComputePoolAdminService computePoolService;

    private final ComputeAllocationAdminService computeAllocationService;

    private final ComputePolicyAdminService computePolicyService;

    private final StoragePoolAdminService storagePoolService;

    private final StorageAllocationAdminService storageAllocationService;

    private final StoragePolicyAdminService storagePolicyService;

    private final AdminResponseMapper mapper;

    public AdminApiDelegateImpl(
        final AdminIdentityService identityService,
        final ComputePoolAdminService computePoolService,
        final ComputeAllocationAdminService computeAllocationService,
        final ComputePolicyAdminService computePolicyService,
        final StoragePoolAdminService storagePoolService,
        final StorageAllocationAdminService storageAllocationService,
        final StoragePolicyAdminService storagePolicyService,
        final AdminResponseMapper mapper
        ){
        this.identityService = identityService;
        this.computePoolService = computePoolService;
        this.computeAllocationService = computeAllocationService;
        this.computePolicyService = computePolicyService;
        this.storagePoolService = storagePoolService;
        this.storageAllocationService = storageAllocationService;
        this.storagePolicyService = storagePolicyService;
        this.mapper = mapper;
        }

    @Override
    public ResponseEntity<AdminIdentity> adminIdentityCreate(final AdminIdentityCreate request)
        {
        IdentityEntity entity = this.identityService.create(
            request
            );
        return ResponseEntity.status(HttpStatus.CREATED).body(
            this.mapper.identity(
                entity
                )
            );
        }

    @Override
    public ResponseEntity<Void> computeAllocationDelete(final UUID uuid)
        {
        this.computeAllocationService.delete(
            uuid
            );
        return ResponseEntity.noContent().build();
        }

    @Override
    public ResponseEntity<AdminComputeAllocation> computeAllocationSelect(final UUID uuid)
        {
        SimpleComputeAllocationEntity entity = this.computeAllocationService.select(
            uuid
            );
        return ResponseEntity.ok(
            this.mapper.computeAllocation(
                entity
                )
            );
        }

    @Override
    public ResponseEntity<AdminComputeAllocation> computeAllocationUpdate(
        final UUID uuid,
        final AdminUpdate request
        ){
        if (!(request instanceof AdminComputeAllocationUpdate update))
            {
            throw new BrokerProblemException(
                ProblemType.INVALID_ALLOCATION,
                "The update command is not a compute allocation update."
                );
            }
        SimpleComputeAllocationEntity entity = this.computeAllocationService.update(
            uuid,
            update
            );
        return ResponseEntity.ok(
            this.mapper.computeAllocation(
                entity
                )
            );
        }

    @Override
    public ResponseEntity<Void> computePolicyDelete(final UUID uuid)
        {
        this.computePolicyService.delete(
            uuid
            );
        return ResponseEntity.noContent().build();
        }

    @Override
    public ResponseEntity<AdminComputePolicy> computePolicySelect(final UUID uuid)
        {
        SimpleComputePoolPolicyEntity entity = this.computePolicyService.select(
            uuid
            );
        return ResponseEntity.ok(
            this.mapper.computePolicy(
                entity
                )
            );
        }

    @Override
    public ResponseEntity<AdminComputePolicy> computePolicyUpdate(
        final UUID uuid,
        final AdminUpdate request
        ){
        SimpleComputePoolPolicyEntity entity = this.computePolicyService.update(
            uuid,
            request
            );
        return ResponseEntity.ok(
            this.mapper.computePolicy(
                entity
                )
            );
        }

    @Override
    public ResponseEntity<AdminProblemDetails> computePoolAllocationCreate(
        final UUID poolUuid,
        final AdminComputeAllocationCreate request
        ){
        SimpleComputeAllocationEntity entity = this.computeAllocationService.create(
            poolUuid,
            request
            );
        return ResponseEntity.<AdminProblemDetails>status(
            HttpStatus.SEE_OTHER
            ).location(
                URI.create(
                    "/admin/allocations/compute/" + entity.getUuid()
                    )
                ).build();
        }

    @Override
    public ResponseEntity<List<AdminComputeAllocation>> computePoolAllocationList(final UUID poolUuid)
        {
        List<AdminComputeAllocation> responses = new ArrayList<>();
        for (SimpleComputeAllocationEntity entity : this.computeAllocationService.list(poolUuid))
            {
            responses.add(
                this.mapper.computeAllocation(
                    entity
                    )
                );
            }
        return ResponseEntity.ok(
            responses
            );
        }

    @Override
    public ResponseEntity<AdminComputePool> computePoolCreate(final AdminComputePoolCreate request)
        {
        SimpleComputeResourcePoolEntity entity = this.computePoolService.create(
            request
            );
        return ResponseEntity.created(
            URI.create("/admin/pools/compute/" + entity.getUuid())
            ).body(
                this.mapper.computePool(
                    entity
                    )
                );
        }

    @Override
    public ResponseEntity<List<AdminComputePool>> computePoolList()
        {
        List<AdminComputePool> responses = new ArrayList<>();
        for (SimpleComputeResourcePoolEntity entity : this.computePoolService.list())
            {
            responses.add(
                this.mapper.computePool(
                    entity
                    )
                );
            }
        return ResponseEntity.ok(
            responses
            );
        }

    @Override
    public ResponseEntity<AdminComputePolicy> computePoolPolicyCreate(
        final UUID poolUuid,
        final AdminComputePolicyCreate request
        ){
        SimpleComputePoolPolicyEntity entity = this.computePolicyService.create(
            poolUuid,
            request
            );
        return ResponseEntity.created(
            URI.create("/admin/policies/compute/" + entity.getUuid())
            ).body(
                this.mapper.computePolicy(
                    entity
                    )
                );
        }

    @Override
    public ResponseEntity<List<AdminComputePolicy>> computePoolPolicyList(final UUID poolUuid)
        {
        List<AdminComputePolicy> responses = new ArrayList<>();
        for (SimpleComputePoolPolicyEntity entity : this.computePolicyService.list(poolUuid))
            {
            responses.add(
                this.mapper.computePolicy(
                    entity
                    )
                );
            }
        return ResponseEntity.ok(
            responses
            );
        }

    @Override
    public ResponseEntity<AdminComputePool> computePoolSelect(final UUID uuid)
        {
        SimpleComputeResourcePoolEntity entity = this.computePoolService.select(
            uuid
            );
        return ResponseEntity.ok(
            this.mapper.computePool(
                entity
                )
            );
        }

    @Override
    public ResponseEntity<AdminComputePool> computePoolUpdate(
        final UUID uuid,
        final AdminUpdate request
        ){
        if (!(request instanceof AdminComputePoolUpdate update))
            {
            throw new BrokerProblemException(
                ProblemType.INVALID_POOL,
                "The update command is not a compute pool update."
                );
            }
        SimpleComputeResourcePoolEntity entity = this.computePoolService.update(
            uuid,
            update
            );
        return ResponseEntity.ok(
            this.mapper.computePool(
                entity
                )
            );
        }

    @Override
    public ResponseEntity<Void> storageAllocationDelete(final UUID uuid)
        {
        this.storageAllocationService.delete(
            uuid
            );
        return ResponseEntity.noContent().build();
        }

    @Override
    public ResponseEntity<AdminStorageAllocation> storageAllocationSelect(final UUID uuid)
        {
        SimpleStorageAllocationEntity entity = this.storageAllocationService.select(
            uuid
            );
        return ResponseEntity.ok(
            this.mapper.storageAllocation(
                entity
                )
            );
        }

    @Override
    public ResponseEntity<AdminStorageAllocation> storageAllocationUpdate(
        final UUID uuid,
        final AdminUpdate request
        ){
        if (!(request instanceof AdminStorageAllocationUpdate update))
            {
            throw new BrokerProblemException(
                ProblemType.INVALID_STORAGE_ALLOCATION,
                "The update command is not a storage allocation update."
                );
            }
        SimpleStorageAllocationEntity entity = this.storageAllocationService.update(
            uuid,
            update
            );
        return ResponseEntity.ok(
            this.mapper.storageAllocation(
                entity
                )
            );
        }

    @Override
    public ResponseEntity<Void> storagePolicyDelete(final UUID uuid)
        {
        this.storagePolicyService.delete(
            uuid
            );
        return ResponseEntity.noContent().build();
        }

    @Override
    public ResponseEntity<AdminStoragePolicy> storagePolicySelect(final UUID uuid)
        {
        SimpleStoragePoolPolicyEntity entity = this.storagePolicyService.select(
            uuid
            );
        return ResponseEntity.ok(
            this.mapper.storagePolicy(
                entity
                )
            );
        }

    @Override
    public ResponseEntity<AdminStoragePolicy> storagePolicyUpdate(
        final UUID uuid,
        final AdminUpdate request
        ){
        SimpleStoragePoolPolicyEntity entity = this.storagePolicyService.update(
            uuid,
            request
            );
        return ResponseEntity.ok(
            this.mapper.storagePolicy(
                entity
                )
            );
        }

    @Override
    public ResponseEntity<AdminProblemDetails> storagePoolAllocationCreate(
        final UUID poolUuid,
        final AdminStorageAllocationCreate request
        ){
        SimpleStorageAllocationEntity entity = this.storageAllocationService.create(
            poolUuid,
            request
            );
        return ResponseEntity.<AdminProblemDetails>status(
            HttpStatus.SEE_OTHER
            ).location(
                URI.create(
                    "/admin/allocations/storage/" + entity.getUuid()
                    )
                ).build();
        }

    @Override
    public ResponseEntity<List<AdminStorageAllocation>> storagePoolAllocationList(final UUID poolUuid)
        {
        List<AdminStorageAllocation> responses = new ArrayList<>();
        for (SimpleStorageAllocationEntity entity : this.storageAllocationService.list(poolUuid))
            {
            responses.add(
                this.mapper.storageAllocation(
                    entity
                    )
                );
            }
        return ResponseEntity.ok(
            responses
            );
        }

    @Override
    public ResponseEntity<AdminStoragePool> storagePoolCreate(final AdminStoragePoolCreate request)
        {
        SimpleStorageResourcePoolEntity entity = this.storagePoolService.create(
            request
            );
        return ResponseEntity.created(
            URI.create("/admin/pools/storage/" + entity.getUuid())
            ).body(
                this.mapper.storagePool(
                    entity
                    )
                );
        }

    @Override
    public ResponseEntity<List<AdminStoragePool>> storagePoolList()
        {
        List<AdminStoragePool> responses = new ArrayList<>();
        for (SimpleStorageResourcePoolEntity entity : this.storagePoolService.list())
            {
            responses.add(
                this.mapper.storagePool(
                    entity
                    )
                );
            }
        return ResponseEntity.ok(
            responses
            );
        }

    @Override
    public ResponseEntity<AdminStoragePolicy> storagePoolPolicyCreate(
        final UUID poolUuid,
        final AdminStoragePolicyCreate request
        ){
        SimpleStoragePoolPolicyEntity entity = this.storagePolicyService.create(
            poolUuid,
            request
            );
        return ResponseEntity.created(
            URI.create("/admin/policies/storage/" + entity.getUuid())
            ).body(
                this.mapper.storagePolicy(
                    entity
                    )
                );
        }

    @Override
    public ResponseEntity<List<AdminStoragePolicy>> storagePoolPolicyList(final UUID poolUuid)
        {
        List<AdminStoragePolicy> responses = new ArrayList<>();
        for (SimpleStoragePoolPolicyEntity entity : this.storagePolicyService.list(poolUuid))
            {
            responses.add(
                this.mapper.storagePolicy(
                    entity
                    )
                );
            }
        return ResponseEntity.ok(
            responses
            );
        }

    @Override
    public ResponseEntity<AdminStoragePool> storagePoolSelect(final UUID uuid)
        {
        SimpleStorageResourcePoolEntity entity = this.storagePoolService.select(
            uuid
            );
        return ResponseEntity.ok(
            this.mapper.storagePool(
                entity
                )
            );
        }

    @Override
    public ResponseEntity<AdminStoragePool> storagePoolUpdate(
        final UUID uuid,
        final AdminUpdate request
        ){
        if (!(request instanceof AdminStoragePoolUpdate update))
            {
            throw new BrokerProblemException(
                ProblemType.INVALID_STORAGE_POOL,
                "The update command is not a storage pool update."
                );
            }
        SimpleStorageResourcePoolEntity entity = this.storagePoolService.update(
            uuid,
            update
            );
        return ResponseEntity.ok(
            this.mapper.storagePool(
                entity
                )
            );
        }

    }
