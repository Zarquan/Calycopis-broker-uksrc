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
 *     "timestamp": "2026-10-20T11:57:26",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.0-rc.2",
 *     "model": "deepseek-flash",
 *     "contribution": {
 *       "value": 100,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-11-16T07:05:00/2026-11-16T08:20:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.0-rc.2",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 18,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-11-17T15:55:00/2026-11-17T18:30:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.0-rc.2",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 20,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-11-18T14:55:00/2026-11-18T17:00:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.0-rc.2",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 20,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "timestamp": "2026-11-28T03:00:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.0-rc.2",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 5,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-11-28T04:50:00/2026-11-28T05:40:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.0-rc.2",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 5,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "interval": "2026-12-07T19:30:00/2026-12-07T20:00:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.2-rc.5",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 5,
 *       "units": "%"
 *       }
 *     },
 *     {
 *     "timestamp": "2026-12-22T11:10:00",
 *     "name": "@deepseek-ai/dsh",
 *     "version": "0.2.2-rc.5",
 *     "model": "deepseek-v4.1-flash-1017",
 *     "contribution": {
 *       "value": 5,
 *       "units": "%"
 *       }
 *     }
 *   ]
 *
 */

package net.ivoa.calycopis.broker.spring.webapp.error;

import java.net.URI;

import org.springframework.http.HttpStatus;

/**
 * The RFC 9457 problem types used by the broker.
 *
 * The type URIs are provisional, and are intended to become part of a
 * registered IVOA problem type namespace.
 *
 */
public enum ProblemType
    {

    INVALID_UPDATE(
        HttpStatus.BAD_REQUEST,
        "invalid-update",
        "Invalid execution session update"
        ),

    EXECUTION_REJECTED(
        HttpStatus.BAD_REQUEST,
        "execution-rejected",
        "Execution request rejected"
        ),

    INVALID_IDENTITY(
        HttpStatus.BAD_REQUEST,
        "invalid-identity",
        "Invalid identity request"
        ),

    IDENTITY_NAME_IN_USE(
        HttpStatus.CONFLICT,
        "identity-name-in-use",
        "Identity name already in use"
        ),

    SESSION_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "session-not-found",
        "Execution session not found"
        ),

    OFFERSET_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "offerset-not-found",
        "Offer set not found"
        ),

    ACCESS_DENIED(
        HttpStatus.FORBIDDEN,
        "access-denied",
        "Access denied"
        ),

    UNAUTHORIZED(
        HttpStatus.UNAUTHORIZED,
        "unauthorized",
        "Unauthorized"
        ),

    INVALID_POOL(
        HttpStatus.BAD_REQUEST,
        "invalid-pool",
        "Invalid compute pool request"
        ),

    POOL_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "pool-not-found",
        "Compute pool not found"
        ),

    POOL_NAME_IN_USE(
        HttpStatus.CONFLICT,
        "pool-name-in-use",
        "Compute pool name already in use"
        ),

    INVALID_STORAGE_POOL(
        HttpStatus.BAD_REQUEST,
        "invalid-storage-pool",
        "Invalid storage pool request"
        ),

    STORAGE_POOL_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "storage-pool-not-found",
        "Storage pool not found"
        ),

    STORAGE_POOL_NAME_IN_USE(
        HttpStatus.CONFLICT,
        "storage-pool-name-in-use",
        "Storage pool name already in use"
        ),

    INVALID_STORAGE_POLICY(
        HttpStatus.BAD_REQUEST,
        "invalid-storage-policy",
        "Invalid storage pool policy request"
        ),

    STORAGE_POLICY_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "storage-policy-not-found",
        "Storage pool policy not found"
        ),

    STORAGE_POLICY_NAME_IN_USE(
        HttpStatus.CONFLICT,
        "storage-policy-name-in-use",
        "Storage pool policy name already in use"
        ),

    INVALID_STORAGE_ALLOCATION(
        HttpStatus.BAD_REQUEST,
        "invalid-storage-allocation",
        "Invalid storage allocation request"
        ),

    STORAGE_ALLOCATION_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "storage-allocation-not-found",
        "Storage allocation not found"
        ),

    STORAGE_ALLOCATION_OVERCOMMITTED(
        HttpStatus.CONFLICT,
        "storage-allocation-overcommitted",
        "Storage allocation would over-commit its pool"
        ),

    INVALID_ALLOCATION(
        HttpStatus.BAD_REQUEST,
        "invalid-allocation",
        "Invalid compute allocation request"
        ),

    ALLOCATION_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "allocation-not-found",
        "Compute allocation not found"
        ),

    ALLOCATION_OVERCOMMITTED(
        HttpStatus.CONFLICT,
        "allocation-overcommitted",
        "Compute allocation would over-commit its pool"
        ),

    INVALID_POLICY(
        HttpStatus.BAD_REQUEST,
        "invalid-policy",
        "Invalid compute pool policy request"
        ),

    POLICY_NOT_FOUND(
        HttpStatus.NOT_FOUND,
        "policy-not-found",
        "Compute pool policy not found"
        ),

    POLICY_NAME_IN_USE(
        HttpStatus.CONFLICT,
        "policy-name-in-use",
        "Compute pool policy name already in use"
        ),

    INTERNAL_ERROR(
        HttpStatus.INTERNAL_SERVER_ERROR,
        "internal-error",
        "Internal server error"
        );

    private static final String TYPE_PREFIX = "urn:ivoa:calycopis:error:";

    private final HttpStatus status;
    private final URI type;
    private final String title;

    ProblemType(
        final HttpStatus status,
        final String slug,
        final String title
        ){
        this.status = status;
        this.type = URI.create(
            TYPE_PREFIX + slug
            );
        this.title = title;
        }

    public HttpStatus getStatus()
        {
        return this.status;
        }

    public URI getTypeUri()
        {
        return this.type;
        }

    public String getTitle()
        {
        return this.title;
        }
    }
