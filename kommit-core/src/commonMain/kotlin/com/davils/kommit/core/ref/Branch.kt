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

private const val NONE: String = "none"

/**
 * A local branch, as [com.davils.kommit.core.Repository.branches] reads it.
 *
 * @property name the name of the branch.
 * @property head the commit the branch points to.
 * @property isCurrent whether the branch is checked out.
 * @property upstream the upstream of the branch, such as `origin/main`, or `null`.
 * @since 1.0.0
 */
public class Branch internal constructor(
    public val name: RefName,
    public val head: ObjectId,
    public val isCurrent: Boolean,
    public val upstream: String?,
) {
    private val fields: List<Any?>
        get() = listOf(name, head, isCurrent, upstream)

    /**
     * Compares every value.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Branch && fields == other.fields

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
    override fun toString(): String {
        val shownUpstream = upstream?.let { text -> SafeText.quoted(text) }
        return "Branch($name, head=$head, isCurrent=$isCurrent, upstream=${shownUpstream ?: NONE})"
    }
}
