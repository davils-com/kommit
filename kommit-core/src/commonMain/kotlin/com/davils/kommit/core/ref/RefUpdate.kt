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

@file:OptIn(DavilsInternal::class)

package com.davils.kommit.core.ref

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

/**
 * What a push did to one ref of the remote, as [PushReport] lists it.
 *
 * @property source the local ref that was pushed, or `null` for a deletion.
 * @property destination the ref of the remote, such as `refs/heads/main`.
 * @property status what happened to it.
 * @property summary how git summarises it, such as `abc1234..def5678` or `[rejected]`.
 * @since 1.0.0
 */
public class RefUpdate internal constructor(
    public val source: String?,
    public val destination: String,
    public val status: UpdateStatus,
    public val summary: String,
) {
    private val fields: List<Any?>
        get() = listOf(source, destination, status, summary)

    /**
     * Compares every value.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is RefUpdate && fields == other.fields

    /**
     * Returns the hash of every value.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = fields.hashCode()

    /**
     * Returns the values, every text from git escaped.
     *
     * @return the value.
     * @since 1.0.0
     */
    override fun toString(): String = "RefUpdate(${SafeText.quoted(destination)}, $status)"
}
