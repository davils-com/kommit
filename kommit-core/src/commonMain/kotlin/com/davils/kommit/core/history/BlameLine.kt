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

import com.davils.kommit.core.ref.ObjectId
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

/**
 * One line of a file and the commit that last changed it, as [History.blame] reads it.
 *
 * @property line the number of the line in the file, from 1.
 * @property commit the commit that last changed the line; all zeros for a change not yet committed.
 * @property originalLine the number of the line in that commit.
 * @property originalPath the path of the file in that commit, which differs after a rename.
 * @property author who wrote the line and when.
 * @property text the line, without its line break.
 * @since 1.0.0
 */
public class BlameLine internal constructor(
    public val line: Int,
    public val commit: ObjectId,
    public val originalLine: Int,
    public val originalPath: String,
    public val author: Identity,
    public val text: String,
) {
    private val fields: List<Any?>
        get() = listOf(line, commit, originalLine, originalPath, author, text)

    /**
     * Compares every value.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is BlameLine && fields == other.fields

    /**
     * Returns the hash of every value.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = fields.hashCode()

    /**
     * Returns the position and the commit, the path escaped; never the text of the line.
     *
     * @return the value.
     * @since 1.0.0
     */
    override fun toString(): String =
        "BlameLine($line, commit=$commit, originalLine=$originalLine, ${SafeText.quoted(originalPath)}, $author)"
}
