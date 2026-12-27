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
 *       "value": 3,
 *       "units": "%"
 *       }
 *     }
 *   ]
 *
 */

package net.ivoa.calycopis.broker.spring.webapp.admin;

import java.util.Optional;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import lombok.extern.slf4j.Slf4j;
import net.ivoa.calycopis.broker.engine.entities.identity.IdentityEntity;
import net.ivoa.calycopis.broker.engine.entities.identity.IdentityEntityFactory;
import net.ivoa.calycopis.broker.spring.webapp.error.BrokerProblemException;
import net.ivoa.calycopis.broker.spring.webapp.error.ProblemType;
import net.ivoa.calycopis.adminapi.spring.model.AdminIdentityCreate;

/**
 * Admin operations for local identities.
 *
 */
@Slf4j
@Service
public class AdminIdentityService
    {

    private final IdentityEntityFactory identityFactory;

    private final PasswordEncoder passwordEncoder;

    public AdminIdentityService(
        final IdentityEntityFactory identityFactory,
        final PasswordEncoder passwordEncoder
        ){
        this.identityFactory = identityFactory;
        this.passwordEncoder = passwordEncoder;
        }

    /**
     * Create a local identity.
     *
     */
    public IdentityEntity create(final AdminIdentityCreate request)
        {
        String username = request.getUsername();
        if (username == null || username.isBlank())
            {
            throw new BrokerProblemException(
                ProblemType.INVALID_IDENTITY,
                "A username is required."
                );
            }

        String password = request.getPassword();
        if (password == null || password.isBlank())
            {
            throw new BrokerProblemException(
                ProblemType.INVALID_IDENTITY,
                "A password is required."
                );
            }

        Optional<IdentityEntity> existing = this.identityFactory.findByUsername(
            username
            );
        if (existing.isPresent())
            {
            log.debug("Identity already exists for username [{}]", username);
            throw new BrokerProblemException(
                ProblemType.IDENTITY_NAME_IN_USE,
                "An identity with username [" + username + "] already exists."
                );
            }

        String passwordHash = this.passwordEncoder.encode(password);
        IdentityEntity identity = this.identityFactory.create(
            username,
            passwordHash
            );

        log.info("Created identity [{}] for username [{}]", identity.getUuid(), username);
        return identity;
        }

    }
