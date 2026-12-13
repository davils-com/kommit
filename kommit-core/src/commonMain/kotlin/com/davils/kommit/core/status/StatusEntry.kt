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

package com.davils.kommit.core.status

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

/**
 * A file that differs between the last commit, the index and the working tree, as [Status] lists it.
 *
 * @property path the path of the file, relative to the root of the working tree.
 * @property previousPath the path the file had before it was renamed or copied, or `null`.
 * @property staged how the file in the index differs from the last commit.
 * @property unstaged how the file in the working tree differs from the index.
 * @property conflict how the sides of a merge disagree about the file, or `null` when it is not in conflict.
 * @since 1.0.0
 */
public class StatusEntry internal constructor(
    public val path: String,
    public val previousPath: String?,
    public val staged: FileState,
    public val unstaged: FileState,
    public val conflict: ConflictKind? = null,
) {
    private val fields: List<Any?>
        get() = listOf(path, previousPath, staged, unstaged, conflict)

    /**
     * Compares every value.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is StatusEntry && fields == other.fields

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
        val shownConflict = conflict?.let { kind -> ", conflict=$kind" }.orEmpty()
        return "StatusEntry(${SafeText.quoted(path)}, staged=$staged, unstaged=$unstaged$shownConflict)"
    }
}
