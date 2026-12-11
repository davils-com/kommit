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

import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.ref.RefName
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

private const val NONE: String = "none"

/**
 * Where the working tree of a repository stands: its commit, its branch and how far that branch is from its upstream.
 *
 * @property head the commit checked out, or `null` before the first commit.
 * @property branch the branch checked out, or `null` when the head is detached.
 * @property upstream the upstream of the branch, such as `origin/main`, or `null` if it has none.
 * @property ahead the commits of the branch that its upstream lacks; `0` without an upstream.
 * @property behind the commits of the upstream that the branch lacks; `0` without an upstream.
 * @since 1.0.0
 */
public class BranchState internal constructor(
    public val head: ObjectId?,
    public val branch: RefName?,
    public val upstream: String?,
    public val ahead: Int,
    public val behind: Int,
) {
    private val fields: List<Any?>
        get() = listOf(head, branch, upstream, ahead, behind)

    /**
     * Compares every value.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is BranchState && fields == other.fields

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
        val shownUpstream = upstream?.let { name -> SafeText.quoted(name) }
        val shownHead = head?.value ?: NONE
        val shownBranch = branch?.value ?: NONE
        return "BranchState(head=$shownHead, branch=$shownBranch, upstream=${shownUpstream ?: NONE}, ahead=$ahead, " +
            "behind=$behind)"
    }
}
