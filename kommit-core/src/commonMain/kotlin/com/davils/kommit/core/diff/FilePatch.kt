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

package com.davils.kommit.core.diff

import com.davils.kommit.core.ref.ObjectId
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

private const val NONE: String = "none"

/**
 * The change of one file in a [Patch].
 *
 * The paths come from the raw output of git, byte for byte, never from the headers of the patch.
 *
 * @property path the path on the new side, relative to the root; the old path for a deleted file.
 * @property previousPath the path on the old side for a renamed or copied file, or `null`.
 * @property kind how the file changed.
 * @property similarity how alike a renamed or copied file is to its source, from 0 to 100, or `null`.
 * @property oldMode the mode on the old side, or `null` for a new file.
 * @property newMode the mode on the new side, or `null` for a deleted file.
 * @property oldId the blob on the old side, or `null` for a new file.
 * @property newId the blob on the new side, or `null` for a deleted file or one in the working tree.
 * @property isBinary whether git did not compare the file line by line; it then has no hunks.
 * @property hunks the regions that changed, in order.
 * @since 1.0.0
 */
public class FilePatch internal constructor(
    public val path: String,
    public val previousPath: String?,
    public val kind: ChangeKind,
    public val similarity: Int?,
    public val oldMode: FileMode?,
    public val newMode: FileMode?,
    public val oldId: ObjectId?,
    public val newId: ObjectId?,
    public val isBinary: Boolean,
    public val hunks: List<Hunk>,
) {
    private val fields: List<Any?>
        get() = listOf(path, previousPath, kind, similarity, oldMode, newMode, oldId, newId, isBinary, hunks)

    /**
     * Compares every value.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is FilePatch && fields == other.fields

    /**
     * Returns the hash of every value.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = fields.hashCode()

    /**
     * Returns the paths escaped, the kind and the number of hunks; never a line of the file.
     *
     * @return the value.
     * @since 1.0.0
     */
    override fun toString(): String {
        val shownPrevious = previousPath?.let { text -> SafeText.quoted(text) } ?: NONE
        return "FilePatch(${SafeText.quoted(path)}, previousPath=$shownPrevious, kind=$kind, " +
            "isBinary=$isBinary, hunks=${hunks.size})"
    }
}
