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

package com.davils.kommit.core.submodule

import com.davils.kommit.core.ref.ObjectId
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

/**
 * A submodule of a repository, as [Submodules.list] reads it.
 *
 * @property path the path of the submodule, relative to the root of the repository.
 * @property commit the commit checked out in the submodule, the recorded commit of one that is not initialized, or
 * `null` for a [SubmoduleState.Conflicted] submodule.
 * @property state how the submodule relates to the recorded commit.
 * @since 1.0.0
 */
public class Submodule internal constructor(
    public val path: String,
    public val commit: ObjectId?,
    public val state: SubmoduleState,
) {
    private val fields: List<Any?>
        get() = listOf(path, commit, state)

    /**
     * Compares every value.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Submodule && fields == other.fields

    /**
     * Returns the hash of every value.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = fields.hashCode()

    /**
     * Returns the values, with the path escaped.
     *
     * @return the value, such as `Submodule("lib", commit=…, Current)`.
     * @since 1.0.0
     */
    override fun toString(): String = "Submodule(${SafeText.quoted(path)}, commit=${commit ?: NONE}, $state)"

    private companion object {
        const val NONE: String = "none"
    }
}
