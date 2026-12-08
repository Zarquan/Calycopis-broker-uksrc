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

package net.ivoa.calycopis.broker.engine.entities.storage.pool.policy;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

/**
 * Unit tests for the storage policy validation.
 *
 */
public class SimpleStoragePoolPolicyValidationTest
    {

    @Test
    public void testValidKindsPass()
        {
        Assertions.assertTrue(
            SimpleStoragePoolPolicyValidation.validate(
                "size-floor",
                "floor",
                8L,
                null,
                null,
                null,
                null
                ).isEmpty()
            );
        Assertions.assertTrue(
            SimpleStoragePoolPolicyValidation.validate(
                "size-ceiling",
                "ceiling",
                null,
                4L,
                null,
                null,
                null
                ).isEmpty()
            );
        Assertions.assertTrue(
            SimpleStoragePoolPolicyValidation.validate(
                "owner",
                "owner",
                null,
                null,
                "alice",
                null,
                null
                ).isEmpty()
            );
        Assertions.assertTrue(
            SimpleStoragePoolPolicyValidation.validate(
                "time-window",
                "window",
                null,
                null,
                null,
                9,
                17
                ).isEmpty()
            );
        }

    @Test
    public void testKindParsingAcceptsBothForms()
        {
        Assertions.assertEquals(
            SimpleStoragePoolPolicyKind.SIZE_FLOOR,
            SimpleStoragePoolPolicyKind.parse("size-floor")
            );
        Assertions.assertEquals(
            SimpleStoragePoolPolicyKind.SIZE_FLOOR,
            SimpleStoragePoolPolicyKind.parse("SIZE_FLOOR")
            );
        Assertions.assertEquals(
            "size-floor",
            SimpleStoragePoolPolicyKind.SIZE_FLOOR.getConfigName()
            );
        }

    @Test
    public void testRequiredAndForbiddenFieldsAreRefused()
        {
        Assertions.assertTrue(
            SimpleStoragePoolPolicyValidation.validate(
                "size-floor",
                "floor",
                null,
                null,
                null,
                null,
                null
                ).isPresent()
            );
        Assertions.assertTrue(
            SimpleStoragePoolPolicyValidation.validate(
                "size-floor",
                "floor",
                8L,
                4L,
                null,
                null,
                null
                ).isPresent()
            );
        Assertions.assertTrue(
            SimpleStoragePoolPolicyValidation.validate(
                "size-ceiling",
                "ceiling",
                null,
                null,
                null,
                null,
                null
                ).isPresent()
            );
        Assertions.assertTrue(
            SimpleStoragePoolPolicyValidation.validate(
                "owner",
                "owner",
                null,
                null,
                null,
                null,
                null
                ).isPresent()
            );
        Assertions.assertTrue(
            SimpleStoragePoolPolicyValidation.validate(
                "time-window",
                "window",
                null,
                null,
                null,
                17,
                9
                ).isPresent()
            );
        Assertions.assertTrue(
            SimpleStoragePoolPolicyValidation.validate(
                "unknown",
                "unknown",
                null,
                null,
                null,
                null,
                null
                ).isPresent()
            );
        }

    @Test
    public void testNameAndPositiveBoundsAreRequired()
        {
        Assertions.assertTrue(
            SimpleStoragePoolPolicyValidation.validate(
                "size-floor",
                "  ",
                8L,
                null,
                null,
                null,
                null
                ).isPresent()
            );
        Assertions.assertTrue(
            SimpleStoragePoolPolicyValidation.validate(
                "size-floor",
                "floor",
                0L,
                null,
                null,
                null,
                null
                ).isPresent()
            );
        }
    }
