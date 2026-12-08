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
 *     along with this software. If not, see <http://www.gnu.org/licenses/>.
 *   </meta:licence>
 * </meta:header>
 *
 * AIMetrics: [
 *     {
 *     "interval": "2026-12-07T19:30:00/2026-12-07T20:00:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.2-rc.5",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 100,
 *       "units": "%"
 *       }
 *     }
 *   ]
 *
 */

package net.ivoa.calycopis.broker.spring.webapp;

import java.util.Optional;

import net.ivoa.calycopis.broker.engine.entities.storage.pool.policy.SimpleStoragePoolPolicyKind;
import net.ivoa.calycopis.broker.engine.entities.storage.pool.policy.SimpleStoragePoolPolicyValidation;
import net.ivoa.calycopis.broker.spring.webapp.error.BrokerProblemException;
import net.ivoa.calycopis.broker.spring.webapp.error.ProblemType;

/**
 * Validation shared by the two storage policy controllers.
 *
 */
final class StoragePolicyRequestValidation
    {
    /**
     * Private constructor, this is a utility class.
     *
     */
    private StoragePolicyRequestValidation()
        {
        }

    /**
     * A policy request that passed validation.
     *
     */
    record ValidatedPolicy(
        SimpleStoragePoolPolicyKind kind,
        String name
        )
        {
        }

    /**
     * Validate a policy request, or refuse it with a 400.
     *
     */
    static ValidatedPolicy validate(final StoragePolicyRequest request)
        {
        if (request == null)
            {
            throw new BrokerProblemException(
                ProblemType.INVALID_STORAGE_POLICY,
                "A storage pool policy request is required."
                );
            }
        Optional<String> error = SimpleStoragePoolPolicyValidation.validate(
            request.kind(),
            request.name(),
            request.minimumSize(),
            request.maximumSize(),
            request.username(),
            request.startHour(),
            request.endHour()
            );
        if (error.isPresent())
            {
            throw new BrokerProblemException(
                ProblemType.INVALID_STORAGE_POLICY,
                error.get()
                );
            }
        SimpleStoragePoolPolicyKind kind = SimpleStoragePoolPolicyKind.parse(
            request.kind()
            );
        return new ValidatedPolicy(
            kind,
            request.name().trim()
            );
        }
    }
