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

package com.davils.kommit.core.history

import com.davils.kommit.core.Repository
import com.davils.kommit.core.ref.Revision
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import kotlin.time.Instant

private const val SUBJECT: String = "log query"

/**
 * The block of [History.log]; every value starts as git's default, except [maxCount].
 *
 * A builder is used once: after [History.log] read it, every change throws [IllegalStateException]. It is not
 * thread-safe.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class LogQueryBuilder internal constructor() : ValidatingBuilder<LogQuery>() {
    override val subject: String get() = SUBJECT

    /**
     * Where the history starts; `HEAD` if `null`.
     *
     * @since 1.0.0
     */
    public var revision: Revision? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The revisions whose history is left out.
     *
     * @since 1.0.0
     */
    public var excluded: List<Revision> = emptyList()
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The most commits to read; [Repository.DEFAULT_LOG_COUNT] by default.
     *
     * @since 1.0.0
     */
    public var maxCount: Int = Repository.DEFAULT_LOG_COUNT
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * How many matching commits are passed over first, for reading a long history page by page.
     *
     * @since 1.0.0
     */
    public var skip: Int = 0
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Only commits committed at or after this time.
     *
     * @since 1.0.0
     */
    public var since: Instant? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Only commits committed at or before this time.
     *
     * @since 1.0.0
     */
    public var until: Instant? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Only commits whose author name or email contains this text, taken literally and never as a pattern.
     *
     * @since 1.0.0
     */
    public var author: String? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Whether only the first parent of a merge is followed.
     *
     * @since 1.0.0
     */
    public var isFirstParent: Boolean = false
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Whether merge commits are left out.
     *
     * @since 1.0.0
     */
    public var isExcludingMerges: Boolean = false
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Only commits that change these paths, relative to the root.
     *
     * @since 1.0.0
     */
    public var paths: List<String> = emptyList()
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Whether the history of the one path in [paths] continues across renames.
     *
     * @since 1.0.0
     */
    public var isFollowingRenames: Boolean = false
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Reads the commits of [to] that [from] does not have, as `from..to`.
     *
     * @param from the revision whose history is left out.
     * @param to where the history starts.
     * @since 1.0.0
     */
    public fun range(from: Revision, to: Revision) {
        revision = to
        excluded = listOf(from)
    }

    override fun assemble(): LogQuery = LogQuery(this)

    /**
     * Returns the name of the type.
     *
     * @return `LogQueryBuilder`.
     * @since 1.0.0
     */
    override fun toString(): String = "LogQueryBuilder"
}
