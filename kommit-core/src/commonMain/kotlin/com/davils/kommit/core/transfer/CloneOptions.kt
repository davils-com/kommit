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

package com.davils.kommit.core.transfer

import com.davils.kommit.core.GitLimits
import com.davils.kommit.core.GitViolationCodes
import com.davils.kommit.core.internal.flag
import com.davils.kommit.core.ref.RefName
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope

private const val DEPTH_MESSAGE: String = "must lie between 1 and ${GitLimits.MAX_DEPTH}"
private const val NONE: String = "none"

/**
 * How [com.davils.kommit.core.Git.clone] clones.
 *
 * @since 1.0.0
 */
public class CloneOptions internal constructor(builder: CloneOptionsBuilder) : Validatable {
    /**
     * The branch to check out, or `null` for the default branch of the remote.
     *
     * @since 1.0.0
     */
    public val branch: RefName? = builder.branch

    /**
     * How many commits of history to fetch, between 1 and [GitLimits.MAX_DEPTH], or `null` for all of it.
     *
     * @since 1.0.0
     */
    public val depth: Int? = builder.depth

    /**
     * Whether the clone has no working tree.
     *
     * @since 1.0.0
     */
    public val isBare: Boolean = builder.isBare

    /**
     * Whether only the history of [branch], or of the default branch, is fetched.
     *
     * @since 1.0.0
     */
    public val isSingleBranch: Boolean = builder.isSingleBranch

    /**
     * What a partial clone leaves on the remote, or `null` for a full clone.
     *
     * @since 1.0.0
     */
    public val filter: CloneFilter? = builder.filter

    /**
     * Whether the submodules are cloned as well, recursively.
     *
     * @since 1.0.0
     */
    public val isRecursingSubmodules: Boolean = builder.isRecursingSubmodules

    /**
     * Receives the progress of the clone while it runs, or `null`; see [CloneOptionsBuilder.onProgress].
     *
     * @since 1.0.0
     */
    public val onProgress: ((TransferProgress) -> Unit)? = builder.onProgress

    internal val arguments: List<String>
        get() = buildList {
            add("--progress".takeIf { onProgress != null } ?: "--quiet")
            addAll(flag("--bare", isBare))
            addAll(listOfNotNull(branch?.let { name -> "--branch=$name" }, depth?.let { count -> "--depth=$count" }))
            add("--single-branch".takeIf { isSingleBranch } ?: "--no-single-branch")
            addAll(listOfNotNull(filter?.option))
            addAll(flag("--recurse-submodules", isRecursingSubmodules))
        }

    /**
     * Checks the depth.
     *
     * @since 1.0.0
     */
    override fun ValidationScope.validate() {
        val isDepthValid = depth?.let { count -> count in 1..GitLimits.MAX_DEPTH } != false
        if (!isDepthValid) fail(::depth, DEPTH_MESSAGE, GitViolationCodes.INVALID_COUNT)
    }

    /**
     * Returns the options; never the callback.
     *
     * @return the value.
     * @since 1.0.0
     */
    override fun toString(): String =
        "CloneOptions(branch=${branch ?: NONE}, depth=${depth ?: NONE}, isBare=$isBare, " +
            "isSingleBranch=$isSingleBranch, filter=${filter ?: NONE}, isRecursingSubmodules=$isRecursingSubmodules)"
}
