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
 * One region of a change in a [FilePatch], with the lines around it.
 *
 * @property oldStart the first line of the region on the old side, from 1; 0 for an empty side.
 * @property oldCount how many lines the region has on the old side.
 * @property newStart the first line of the region on the new side, from 1; 0 for an empty side.
 * @property newCount how many lines the region has on the new side.
 * @property section the text git shows after the header, such as the enclosing function; never shown by [toString].
 * @property lines the lines of the region in order.
 * @since 1.0.0
 */
public class Hunk internal constructor(
    public val oldStart: Int,
    public val oldCount: Int,
    public val newStart: Int,
    public val newCount: Int,
    public val section: String,
    public val lines: List<DiffLine>,
) {
    private val fields: List<Any>
        get() = listOf(oldStart, oldCount, newStart, newCount, section, lines)

    /**
     * Compares every value.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Hunk && fields == other.fields

    /**
     * Returns the hash of every value.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = fields.hashCode()

    /**
     * Returns the region as git writes it in its header, and the number of lines.
     *
     * @return the value, such as `Hunk(-1,3 +1,4, lines=5)`.
     * @since 1.0.0
     */
    override fun toString(): String = "Hunk(-$oldStart,$oldCount +$newStart,$newCount, lines=${lines.size})"
}
