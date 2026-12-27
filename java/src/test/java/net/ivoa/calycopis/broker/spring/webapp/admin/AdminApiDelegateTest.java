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
 *       "value": 9,
 *       "units": "%"
 *       }
 *     }
 *   ]
 *
 */

package net.ivoa.calycopis.broker.spring.webapp.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import net.ivoa.calycopis.broker.engine.entities.compute.allocation.simple.SimpleComputeAllocationEntity;
import net.ivoa.calycopis.broker.engine.entities.compute.pool.simple.SimpleComputeResourcePoolEntity;
import net.ivoa.calycopis.broker.spring.webapp.error.BrokerProblemException;
import net.ivoa.calycopis.broker.spring.webapp.error.ProblemType;
import net.ivoa.calycopis.adminapi.spring.api.AdminApiDelegate;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputeAllocationCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputePool;
import net.ivoa.calycopis.adminapi.spring.model.AdminComputePoolCreate;
import net.ivoa.calycopis.adminapi.spring.model.AdminProblemDetails;
import net.ivoa.calycopis.adminapi.spring.model.AdminStoragePoolUpdate;

/**
 * Tests the generated admin delegate adapter.
 *
 */
public class AdminApiDelegateTest
    {

    private AdminIdentityService identityService;
    private ComputePoolAdminService computePoolService;
    private ComputeAllocationAdminService computeAllocationService;
    private ComputePolicyAdminService computePolicyService;
    private StoragePoolAdminService storagePoolService;
    private StorageAllocationAdminService storageAllocationService;
    private StoragePolicyAdminService storagePolicyService;
    private AdminApiDelegateImpl delegate;

    @BeforeEach
    public void setup()
        {
        this.identityService = Mockito.mock(
            AdminIdentityService.class
            );
        this.computePoolService = Mockito.mock(
            ComputePoolAdminService.class
            );
        this.computeAllocationService = Mockito.mock(
            ComputeAllocationAdminService.class
            );
        this.computePolicyService = Mockito.mock(
            ComputePolicyAdminService.class
            );
        this.storagePoolService = Mockito.mock(
            StoragePoolAdminService.class
            );
        this.storageAllocationService = Mockito.mock(
            StorageAllocationAdminService.class
            );
        this.storagePolicyService = Mockito.mock(
            StoragePolicyAdminService.class
            );
        this.delegate = new AdminApiDelegateImpl(
            this.identityService,
            this.computePoolService,
            this.computeAllocationService,
            this.computePolicyService,
            this.storagePoolService,
            this.storageAllocationService,
            this.storagePolicyService,
            new AdminResponseMapper()
            );
        }

    @Test
    public void computePoolCreateReturnsCreatedWithLocation()
        {
        UUID identifier = UUID.randomUUID();
        SimpleComputeResourcePoolEntity entity = Mockito.mock(
            SimpleComputeResourcePoolEntity.class
            );
        Mockito.when(
            entity.getUuid()
            ).thenReturn(
                identifier
                );
        Mockito.when(
            entity.getName()
            ).thenReturn(
                "created"
                );
        Mockito.when(
            entity.getDescription()
            ).thenReturn(
                "description"
                );
        Mockito.when(
            entity.getPriority()
            ).thenReturn(
                1
                );
        Mockito.when(
            entity.isEnabled()
            ).thenReturn(
                true
                );
        Mockito.when(
            entity.getCreated()
            ).thenReturn(
                Instant.now()
                );
        Mockito.when(
            this.computePoolService.create(
                Mockito.any(
                    AdminComputePoolCreate.class
                    )
                )
            ).thenReturn(
                entity
                );

        ResponseEntity<AdminComputePool> response = this.delegate.computePoolCreate(
            new AdminComputePoolCreate(
                "created"
                )
            );
        assertEquals(
            HttpStatus.CREATED,
            response.getStatusCode()
            );
        assertEquals(
            "/admin/pools/compute/" + identifier,
            response.getHeaders().getLocation().toString()
            );
        assertEquals(
            "created",
            response.getBody().getName()
            );
        }

    @Test
    public void computeAllocationCreateReturnsSeeOtherWithLocation()
        {
        UUID poolIdentifier = UUID.randomUUID();
        UUID allocationIdentifier = UUID.randomUUID();
        SimpleComputeAllocationEntity entity = Mockito.mock(
            SimpleComputeAllocationEntity.class
            );
        Mockito.when(
            entity.getUuid()
            ).thenReturn(
                allocationIdentifier
                );
        Mockito.when(
            this.computeAllocationService.create(
                ArgumentMatchers.eq(
                    poolIdentifier
                    ),
                Mockito.any(
                    AdminComputeAllocationCreate.class
                    )
                )
            ).thenReturn(
                entity
                );

        ResponseEntity<AdminProblemDetails> response = this.delegate.computePoolAllocationCreate(
            poolIdentifier,
            new AdminComputeAllocationCreate(
                1L,
                1L
                )
            );
        assertEquals(
            HttpStatus.SEE_OTHER,
            response.getStatusCode()
            );
        assertEquals(
            "/admin/allocations/compute/" + allocationIdentifier,
            response.getHeaders().getLocation().toString()
            );
        }

    @Test
    public void computePoolUpdateRejectsAStoragePoolUpdate()
        {
        BrokerProblemException exception = assertThrows(
            BrokerProblemException.class,
            () -> this.delegate.computePoolUpdate(
                UUID.randomUUID(),
                new AdminStoragePoolUpdate(
                    "uri:storage-pool-update"
                    )
                )
            );
        assertEquals(
            ProblemType.INVALID_POOL,
            exception.getProblemType()
            );
        }

    @Test
    public void everyGeneratedOperationIsImplemented()
        {
        int operations = 0;
        for (Method method : AdminApiDelegate.class.getDeclaredMethods())
            {
            if (method.isDefault() && !"getRequest".equals(method.getName()))
                {
                operations++;
                try {
                    Method implementation = AdminApiDelegateImpl.class.getMethod(
                        method.getName(),
                        method.getParameterTypes()
                        );
                    assertEquals(
                        AdminApiDelegateImpl.class,
                        implementation.getDeclaringClass(),
                        "Delegate operation not implemented: " + method.getName()
                        );
                    }
                catch (NoSuchMethodException exception) {
                    throw new AssertionError(
                        "Delegate operation not implemented: " + method.getName(),
                        exception
                        );
                    }
                }
            else {
                assertTrue(
                    !method.isDefault() || "getRequest".equals(method.getName())
                    );
                }
            }
        assertEquals(
            29,
            operations
            );
        assertTrue(
            operations > 0
            );
        }

    }
