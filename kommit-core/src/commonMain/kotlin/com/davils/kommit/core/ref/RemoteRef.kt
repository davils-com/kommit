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
 * A reference of a remote, as [Remotes.listRemote] reads it.
 *
 * @property name the full name, such as `HEAD`, `refs/heads/main` or `refs/tags/v1.0.0^{}` for the commit behind an
 * annotated tag; text from the remote, shown escaped.
 * @property id the object it points to.
 * @since 1.0.0
 */
public class RemoteRef internal constructor(
    public val name: String,
    public val id: ObjectId,
) {
    private val fields: List<Any?>
        get() = listOf(name, id)

    /**
     * Compares every value.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is RemoteRef && fields == other.fields

    /**
     * Returns the hash of every value.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = fields.hashCode()

    /**
     * Returns the values, the name escaped.
     *
     * @return the value.
     * @since 1.0.0
     */
    override fun toString(): String = "RemoteRef(${SafeText.quoted(name)}, id=$id)"
}
