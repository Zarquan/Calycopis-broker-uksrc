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
 *     "timestamp": "2026-12-22T11:10:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.2-rc.5",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 20,
 *       "units": "%"
 *       }
 *     }
 *   ]
 *
 */

package net.ivoa.calycopis.broker.spring.webapp;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import net.ivoa.calycopis.broker.engine.entities.identity.IdentityEntity;
import net.ivoa.calycopis.broker.engine.entities.identity.IdentityEntityFactory;
import net.ivoa.calycopis.broker.spring.webapp.error.ProblemDetailsAdvice;
import net.ivoa.calycopis.broker.spring.webapp.error.ProblemDetailsFactory;

/**
 * Tests for the admin identity error responses.
 *
 */
public class AdminIdentityControllerTest
    {

    private IdentityEntityFactory identityFactory;
    private PasswordEncoder passwordEncoder;
    private MockMvc mockMvc;

    @BeforeEach
    public void setup()
        {
        this.identityFactory = Mockito.mock(
            IdentityEntityFactory.class
            );
        this.passwordEncoder = Mockito.mock(
            PasswordEncoder.class
            );
        ProblemDetailsAdvice advice = new ProblemDetailsAdvice(
            new ProblemDetailsFactory()
            );
        advice.setMessageSource(
            new StaticMessageSource()
            );
        this.mockMvc = MockMvcBuilders.standaloneSetup(
            new AdminIdentityController(
                this.identityFactory,
                this.passwordEncoder
                )
            ).setControllerAdvice(
                advice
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
                jsonPath("$.instance").value("/admin/identities")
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
            );
        }

    @Test
    public void duplicateIdentityReturnsProblemDetails() throws Exception
        {
        IdentityEntity existing = Mockito.mock(
            IdentityEntity.class
            );
        Mockito.when(
            this.identityFactory.findByUsername("alice")
            ).thenReturn(
                Optional.of(
                    existing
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
            this.identityFactory.findByUsername("alice")
            ).thenReturn(
                Optional.empty()
                );
        Mockito.when(
            this.passwordEncoder.encode("secret")
            ).thenReturn(
                "hash"
                );
        Mockito.when(
            this.identityFactory.create(
                "alice",
                "hash"
                )
            ).thenReturn(
                created
                );
        Mockito.when(
            created.getUuid()
            ).thenReturn(
                UUID.fromString(
                    "00000000-0000-0000-0000-000000000001"
                    )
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
    }
