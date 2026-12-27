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
 *       "value": 2,
 *       "units": "%"
 *       }
 *     }
 *   ]
 *
 */

package net.ivoa.calycopis.broker.spring.webapp.admin;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import net.ivoa.calycopis.broker.engine.entities.identity.IdentityEntity;
import net.ivoa.calycopis.broker.spring.webapp.error.BrokerProblemException;
import net.ivoa.calycopis.broker.spring.webapp.error.ProblemDetailsAdvice;
import net.ivoa.calycopis.broker.spring.webapp.error.ProblemDetailsFactory;
import net.ivoa.calycopis.broker.spring.webapp.error.ProblemType;
import net.ivoa.calycopis.adminapi.spring.api.AdminApiController;
import net.ivoa.calycopis.adminapi.spring.model.AdminIdentityCreate;

/**
 * Tests the generated admin controller, validation and problem mapping.
 *
 */
public class AdminApiControllerTest
    {

    private AdminIdentityService identityService;
    private ComputePoolAdminService computePoolService;
    private ComputeAllocationAdminService computeAllocationService;
    private ComputePolicyAdminService computePolicyService;
    private StoragePoolAdminService storagePoolService;
    private StorageAllocationAdminService storageAllocationService;
    private StoragePolicyAdminService storagePolicyService;
    private MockMvc mockMvc;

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
        AdminApiDelegateImpl delegate = new AdminApiDelegateImpl(
            this.identityService,
            this.computePoolService,
            this.computeAllocationService,
            this.computePolicyService,
            this.storagePoolService,
            this.storageAllocationService,
            this.storagePolicyService,
            new AdminResponseMapper()
            );
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        ProblemDetailsAdvice advice = new ProblemDetailsAdvice(
            new ProblemDetailsFactory()
            );
        advice.setMessageSource(
            new StaticMessageSource()
            );
        this.mockMvc = MockMvcBuilders.standaloneSetup(
            new AdminApiController(
                delegate
                )
            ).setControllerAdvice(
                advice
            ).setValidator(
                validator
            ).addPlaceholderValue(
                "openapi.calycopisAdminWebService.base-path",
                ""
            ).build();
        }

    @Test
    public void missingUsernameReturnsProblemDetails() throws Exception
        {
        this.mockMvc.perform(
            post("/admin/identities")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"secret\"}")
            ).andExpect(
                status().isBadRequest()
            ).andExpect(
                content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
            ).andExpect(
                jsonPath("$.type").value("urn:ivoa:calycopis:error:invalid-identity")
            ).andExpect(
                jsonPath("$.status").value(400)
            ).andExpect(
                jsonPath("$.detail").value(containsString("username"))
            ).andExpect(
                jsonPath("$.instance").value("/admin/identities")
            );
        Mockito.verifyNoInteractions(
            this.identityService
            );
        }

    @Test
    public void missingPasswordReturnsProblemDetails() throws Exception
        {
        this.mockMvc.perform(
            post("/admin/identities")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"alice\"}")
            ).andExpect(
                status().isBadRequest()
            ).andExpect(
                content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
            ).andExpect(
                jsonPath("$.type").value("urn:ivoa:calycopis:error:invalid-identity")
            ).andExpect(
                jsonPath("$.status").value(400)
            ).andExpect(
                jsonPath("$.detail").value(containsString("password"))
            );
        Mockito.verifyNoInteractions(
            this.identityService
            );
        }

    @Test
    public void duplicateIdentityReturnsProblemDetails() throws Exception
        {
        Mockito.when(
            this.identityService.create(
                Mockito.any(
                    AdminIdentityCreate.class
                    )
                )
            ).thenThrow(
                new BrokerProblemException(
                    ProblemType.IDENTITY_NAME_IN_USE,
                    "An identity with username [alice] already exists."
                    )
                );

        this.mockMvc.perform(
            post("/admin/identities")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"alice\",\"password\":\"secret\"}")
            ).andExpect(
                status().isConflict()
            ).andExpect(
                content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
            ).andExpect(
                jsonPath("$.type").value("urn:ivoa:calycopis:error:identity-name-in-use")
            ).andExpect(
                jsonPath("$.status").value(409)
            ).andExpect(
                jsonPath("$.detail").value(containsString("alice"))
            );
        }

    @Test
    public void createdIdentityStillReturnsJson() throws Exception
        {
        IdentityEntity created = Mockito.mock(
            IdentityEntity.class
            );
        Mockito.when(
            created.getUuid()
            ).thenReturn(
                UUID.fromString(
                    "00000000-0000-0000-0000-000000000001"
                    )
                );
        Mockito.when(
            created.getUsername()
            ).thenReturn(
                "alice"
                );
        Mockito.when(
            this.identityService.create(
                Mockito.any(
                    AdminIdentityCreate.class
                    )
                )
            ).thenReturn(
                created
                );

        this.mockMvc.perform(
            post("/admin/identities")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"alice\",\"password\":\"secret\"}")
            ).andExpect(
                status().isCreated()
            ).andExpect(
                content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON)
            ).andExpect(
                jsonPath("$.uuid").value("00000000-0000-0000-0000-000000000001")
            ).andExpect(
                jsonPath("$.username").value("alice")
            );
        }

    @Test
    public void missingPoolNameReturnsInvalidPoolProblem() throws Exception
        {
        this.mockMvc.perform(
            post("/admin/pools/compute")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content("{}")
            ).andExpect(
                status().isBadRequest()
            ).andExpect(
                content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
            ).andExpect(
                jsonPath("$.type").value("urn:ivoa:calycopis:error:invalid-pool")
            );
        Mockito.verifyNoInteractions(
            this.computePoolService
            );
        }

    @Test
    public void missingAllocationValuesReturnsInvalidAllocationProblem() throws Exception
        {
        this.mockMvc.perform(
            post(
                "/admin/pools/compute/" + UUID.randomUUID() + "/allocations"
                )
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_PROBLEM_JSON)
                .content("{}")
            ).andExpect(
                status().isBadRequest()
            ).andExpect(
                content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
            ).andExpect(
                jsonPath("$.type").value("urn:ivoa:calycopis:error:invalid-allocation")
            );
        Mockito.verifyNoInteractions(
            this.computeAllocationService
            );
        }

    @Test
    public void missingPolicyValuesReturnsInvalidPolicyProblem() throws Exception
        {
        this.mockMvc.perform(
            post(
                "/admin/pools/compute/" + UUID.randomUUID() + "/policies"
                )
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content("{\"kind\":\"memory-floor\"}")
            ).andExpect(
                status().isBadRequest()
            ).andExpect(
                content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
            ).andExpect(
                jsonPath("$.type").value("urn:ivoa:calycopis:error:invalid-policy")
            );
        Mockito.verifyNoInteractions(
            this.computePolicyService
            );
        }

    @Test
    public void invalidStorageClassReturnsStoragePoolProblem() throws Exception
        {
        this.mockMvc.perform(
            post("/admin/pools/storage")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"pool\",\"storageClass\":\"TAPE\"}")
            ).andExpect(
                status().isBadRequest()
            ).andExpect(
                content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
            ).andExpect(
                jsonPath("$.type").value("urn:ivoa:calycopis:error:invalid-storage-pool")
            );
        Mockito.verifyNoInteractions(
            this.storagePoolService
            );
        }

    @Test
    public void malformedPoolIdentifierReturnsInvalidPoolProblem() throws Exception
        {
        this.mockMvc.perform(
            get("/admin/pools/compute/not-a-uuid")
                .accept(MediaType.APPLICATION_JSON)
            ).andExpect(
                status().isBadRequest()
            ).andExpect(
                content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
            ).andExpect(
                jsonPath("$.type").value("urn:ivoa:calycopis:error:invalid-pool")
            );
        Mockito.verifyNoInteractions(
            this.computePoolService
            );
        }

    }
