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

package com.davils.kommit.core.history

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

private const val BINARY: String = "binary"

/**
 * A file that a diff changes, as [com.davils.kommit.core.Repository.diff] reads it.
 *
 * @property path the path of the file after the change.
 * @property previousPath the path before a rename or a copy, or `null`.
 * @property additions the lines added, or `null` for a binary file.
 * @property deletions the lines deleted, or `null` for a binary file.
 * @since 1.0.0
 */
public class FileChange internal constructor(
    public val path: String,
    public val previousPath: String?,
    public val additions: Int?,
    public val deletions: Int?,
) {
    private val fields: List<Any?>
        get() = listOf(path, previousPath, additions, deletions)

    /**
     * Whether git treats the file as binary and counts no lines.
     *
     * @since 1.0.0
     */
    public val isBinary: Boolean get() = additions == null

    /**
     * Compares every value.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is FileChange && fields == other.fields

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
        val counts = "additions=${additions ?: BINARY}, deletions=${deletions ?: BINARY}"
        return "FileChange(${SafeText.quoted(path)}, $counts)"
    }
}
