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

/**
 * The storage pool policy kinds this stage understands.
 *
 */
public enum SimpleStoragePoolPolicyKind
    {
    SIZE_FLOOR,
    SIZE_CEILING,
    OWNER,
    TIME_WINDOW;

    /**
     * Parse a kind written in configuration or JSON.
     *
     * Accepts the upper-case enum name and the lower-case hyphenated form.
     *
     */
    public static SimpleStoragePoolPolicyKind parse(final String text)
        {
        if (text == null)
            {
            throw new IllegalArgumentException("A storage pool policy needs a kind.");
            }
        String normalised = text.trim()
            .toUpperCase()
            .replace('-', '_');
        return SimpleStoragePoolPolicyKind.valueOf(
            normalised
            );
        }

    /**
     * The lower-case hyphenated form used in responses and configuration.
     *
     */
    public String getConfigName()
        {
        return this.name()
            .toLowerCase()
            .replace('_', '-');
        }
    }
