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

import com.davils.kommit.core.GitLimits
import com.davils.kommit.core.GitViolationCodes
import com.davils.kommit.core.isValidPath
import com.davils.kommit.core.ref.Revision
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope

private const val CONTEXT_MESSAGE: String = "must lie between 0 and ${GitLimits.MAX_CONTEXT_LINES}"
private const val PATHS_MESSAGE: String =
    "must be at most ${GitLimits.MAX_PATHS} paths of 1 to ${GitLimits.MAX_PATH_LENGTH} characters without NUL"
private const val TO_MESSAGE: String = "needs from"
private const val NONE: String = "none"

/**
 * What [com.davils.kommit.core.Repository.patch] compares, and how.
 *
 * Without [from], the working tree is compared with the index, or the index with `HEAD` if [isStaged]. With [from]
 * alone, [from] is compared with the working tree, or with the index if [isStaged]. With both, [from] is compared with
 * [to].
 *
 * @since 1.0.0
 */
public class DiffOptions internal constructor(builder: DiffOptionsBuilder) : Validatable {
    /**
     * The old side, or `null`.
     *
     * @since 1.0.0
     */
    public val from: Revision? = builder.from

    /**
     * The new side, or `null`; needs [from].
     *
     * @since 1.0.0
     */
    public val to: Revision? = builder.to

    /**
     * Whether the index is the new side instead of the working tree.
     *
     * @since 1.0.0
     */
    public val isStaged: Boolean = builder.isStaged

    /**
     * Only these paths, relative to the root; every path if empty.
     *
     * @since 1.0.0
     */
    public val paths: List<String> = builder.paths.immutableList()

    /**
     * How many unchanged lines surround each change, between 0 and [GitLimits.MAX_CONTEXT_LINES].
     *
     * @since 1.0.0
     */
    public val contextLines: Int = builder.contextLines

    /**
     * How changes of whitespace count.
     *
     * @since 1.0.0
     */
    public val whitespace: Whitespace = builder.whitespace

    /**
     * Whether renames and copies are detected.
     *
     * @since 1.0.0
     */
    public val isDetectingRenames: Boolean = builder.isDetectingRenames

    internal val arguments: List<String>
        get() = buildList {
            add("-U$contextLines")
            add("--find-renames".takeIf { isDetectingRenames } ?: "--no-renames")
            addAll(whitespace.options)
        }

    /**
     * Checks every limit.
     *
     * @since 1.0.0
     */
    override fun ValidationScope.validate() {
        if (contextLines !in 0..GitLimits.MAX_CONTEXT_LINES) {
            fail(::contextLines, CONTEXT_MESSAGE, GitViolationCodes.INVALID_COUNT)
        }
        val isPathsValid = paths.size <= GitLimits.MAX_PATHS && paths.all(::isValidPath)
        if (!isPathsValid) fail(::paths, PATHS_MESSAGE, GitViolationCodes.INVALID_PATHS)
        if (to != null && from == null) fail(::to, TO_MESSAGE, GitViolationCodes.INVALID_PATHS)
    }

    /**
     * Returns the options; the paths only as a count.
     *
     * @return the value.
     * @since 1.0.0
     */
    override fun toString(): String =
        "DiffOptions(from=${from ?: NONE}, to=${to ?: NONE}, isStaged=$isStaged, paths=${paths.size}, " +
            "contextLines=$contextLines, whitespace=$whitespace, isDetectingRenames=$isDetectingRenames)"
}
