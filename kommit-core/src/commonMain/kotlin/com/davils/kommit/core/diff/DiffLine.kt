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

package com.davils.kommit.core.diff

/**
 * One line of a [Hunk].
 *
 * @property kind whether the line is context, added or removed.
 * @property text the line, without its marker and its line break; content of the repository, never shown by
 * [toString].
 * @property hasNewline whether the line ends in a line break; only the last line of a file can lack one.
 * @since 1.0.0
 */
public class DiffLine internal constructor(
    public val kind: DiffLineKind,
    public val text: String,
    public val hasNewline: Boolean,
) {
    private val fields: List<Any>
        get() = listOf(kind, text, hasNewline)

    /**
     * Compares every value.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is DiffLine && fields == other.fields

    /**
     * Returns the hash of every value.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = fields.hashCode()

    /**
     * Returns the kind and the length of the line, never its text.
     *
     * @return the value, such as `DiffLine(Added, length=12, hasNewline=true)`.
     * @since 1.0.0
     */
    override fun toString(): String = "DiffLine($kind, length=${text.length}, hasNewline=$hasNewline)"
}
