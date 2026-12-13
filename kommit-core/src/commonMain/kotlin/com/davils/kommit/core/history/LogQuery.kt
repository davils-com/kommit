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

import com.davils.kommit.core.GitLimits
import com.davils.kommit.core.GitViolationCodes
import com.davils.kommit.core.isBounded
import com.davils.kommit.core.isControl
import com.davils.kommit.core.isValidPath
import com.davils.kommit.core.ref.Revision
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import com.davils.kore.core.text.SafeText
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlin.time.Instant

private const val COUNT_MESSAGE: String = "must lie between 1 and ${GitLimits.MAX_LOG_COUNT}"
private const val SKIP_MESSAGE: String = "must lie between 0 and ${GitLimits.MAX_SKIP}"
private const val AUTHOR_MESSAGE: String =
    "must be 1 to ${GitLimits.MAX_NAME_LENGTH} characters without control characters"
private const val PATHS_MESSAGE: String =
    "must be at most ${GitLimits.MAX_PATHS} paths of 1 to ${GitLimits.MAX_PATH_LENGTH} characters without NUL"
private const val FOLLOW_MESSAGE: String = "renames are followed for exactly one path"
private const val SPAN_MESSAGE: String = "must not lie after until"
private const val NONE: String = "none"

/**
 * What [History.log] reads: the commits reachable from [revision] and not from any of [excluded], filtered, newest
 * first.
 *
 * Built by [History.log] through [LogQueryBuilder]; a query that breaks a limit is refused before git starts.
 *
 * @since 1.0.0
 */
public class LogQuery internal constructor(builder: LogQueryBuilder) : Validatable {
    /**
     * Where the history starts; `HEAD` if `null`.
     *
     * @since 1.0.0
     */
    public val revision: Revision? = builder.revision

    /**
     * The revisions whose history is left out, as in `from..to`.
     *
     * @since 1.0.0
     */
    public val excluded: List<Revision> = builder.excluded.immutableList()

    /**
     * The most commits to read, between 1 and [GitLimits.MAX_LOG_COUNT].
     *
     * @since 1.0.0
     */
    public val maxCount: Int = builder.maxCount

    /**
     * How many matching commits are passed over first, between 0 and [GitLimits.MAX_SKIP].
     *
     * @since 1.0.0
     */
    public val skip: Int = builder.skip

    /**
     * Only commits committed at or after this time, or `null`.
     *
     * @since 1.0.0
     */
    public val since: Instant? = builder.since

    /**
     * Only commits committed at or before this time, or `null`.
     *
     * @since 1.0.0
     */
    public val until: Instant? = builder.until

    /**
     * Only commits whose author name or email contains this text literally, or `null`.
     *
     * @since 1.0.0
     */
    public val author: String? = builder.author

    /**
     * Whether only the first parent of a merge is followed.
     *
     * @since 1.0.0
     */
    public val isFirstParent: Boolean = builder.isFirstParent

    /**
     * Whether merge commits are left out.
     *
     * @since 1.0.0
     */
    public val isExcludingMerges: Boolean = builder.isExcludingMerges

    /**
     * Only commits that change these paths, relative to the root; every commit if empty.
     *
     * @since 1.0.0
     */
    public val paths: List<String> = builder.paths.immutableList()

    /**
     * Whether the history of the one path in [paths] continues across renames.
     *
     * @since 1.0.0
     */
    public val isFollowingRenames: Boolean = builder.isFollowingRenames

    /**
     * Checks every limit of the query.
     *
     * @since 1.0.0
     */
    override fun ValidationScope.validate() {
        if (maxCount !in 1..GitLimits.MAX_LOG_COUNT) fail(::maxCount, COUNT_MESSAGE, GitViolationCodes.INVALID_COUNT)
        if (skip !in 0..GitLimits.MAX_SKIP) fail(::skip, SKIP_MESSAGE, GitViolationCodes.INVALID_COUNT)
        val isAuthorValid = author?.let(::isValidAuthor) != false
        if (!isAuthorValid) fail(::author, AUTHOR_MESSAGE, GitViolationCodes.INVALID_TEXT)
        val isPathsValid = paths.size <= GitLimits.MAX_PATHS && paths.all(::isValidPath)
        if (!isPathsValid) fail(::paths, PATHS_MESSAGE, GitViolationCodes.INVALID_PATHS)
        if (isFollowingRenames && paths.size != 1) {
            fail(::isFollowingRenames, FOLLOW_MESSAGE, GitViolationCodes.INVALID_PATHS)
        }
        val isSpanValid = listOfNotNull(since, until).let { span -> span.size < 2 || span[0] <= span[1] }
        if (!isSpanValid) fail(::since, SPAN_MESSAGE, GitViolationCodes.INVALID_SPAN)
    }

    /**
     * Returns the query, the author and the paths escaped.
     *
     * @return the value.
     * @since 1.0.0
     */
    override fun toString(): String {
        val shownAuthor = author?.let { text -> SafeText.quoted(text) } ?: NONE
        return "LogQuery(revision=${revision ?: NONE}, excluded=$excluded, maxCount=$maxCount, skip=$skip, " +
            "since=${since ?: NONE}, until=${until ?: NONE}, author=$shownAuthor, isFirstParent=$isFirstParent, " +
            "isExcludingMerges=$isExcludingMerges, paths=${paths.size}, isFollowingRenames=$isFollowingRenames)"
    }

    private fun isValidAuthor(text: String): Boolean =
        isBounded(text, GitLimits.MAX_NAME_LENGTH) && text.none(::isControl)
}
