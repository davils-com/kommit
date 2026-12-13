/*
 * Copyright 2026 Davils
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.davils.kommit.core.history

/**
 * How two histories differ, as [History.count] reads it.
 *
 * @property ahead the commits only the first revision has.
 * @property behind the commits only the second revision has.
 * @since 1.0.0
 */
public class AheadBehind internal constructor(public val ahead: Int, public val behind: Int) {
    private val fields: List<Int>
        get() = listOf(ahead, behind)

    /**
     * Compares both counts.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is AheadBehind && fields == other.fields

    /**
     * Returns the hash of both counts.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = fields.hashCode()

    /**
     * Returns both counts.
     *
     * @return the value, such as `AheadBehind(ahead=2, behind=0)`.
     * @since 1.0.0
     */
    override fun toString(): String = "AheadBehind(ahead=$ahead, behind=$behind)"
}
