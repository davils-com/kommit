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

package com.davils.kommit.core.worktree

import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.ref.RefName
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

/**
 * A working tree of a repository, the main one or a linked one, as [Worktrees.list] reads it.
 *
 * @property path the absolute path of the working tree.
 * @property head the commit checked out, or `null` for a bare repository or a branch without commits.
 * @property branch the branch checked out, or `null` for a detached head or a bare repository.
 * @property isBare whether this is a bare repository without a working tree.
 * @property isLocked whether the working tree is locked against pruning.
 * @property isPrunable whether git would prune the working tree, because its directory is gone.
 * @since 1.0.0
 */
public class Worktree internal constructor(
    public val path: String,
    public val head: ObjectId?,
    public val branch: RefName?,
    public val isBare: Boolean,
    public val isLocked: Boolean,
    public val isPrunable: Boolean,
) {
    private val fields: List<Any?>
        get() = listOf(path, head, branch, isBare, isLocked, isPrunable)

    /**
     * Compares every value.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Worktree && fields == other.fields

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
     * @return the value, such as `Worktree("/repo", head=…, branch=main, isBare=false, …)`.
     * @since 1.0.0
     */
    override fun toString(): String = "Worktree(${SafeText.quoted(path)}, head=${head ?: NONE}, " +
        "branch=${branch ?: NONE}, isBare=$isBare, isLocked=$isLocked, isPrunable=$isPrunable)"

    private companion object {
        const val NONE: String = "none"
    }
}
