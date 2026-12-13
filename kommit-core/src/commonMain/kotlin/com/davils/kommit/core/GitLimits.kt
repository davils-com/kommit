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

package com.davils.kommit.core

/**
 * The upper bounds that kommit holds names, paths, messages and the output of git to.
 *
 * A value beyond a limit is refused before git is started. Raising a limit is a compatible change, lowering one a
 * breaking change.
 *
 * @since 1.0.0
 */
public object GitLimits {
    /**
     * The longest name of a branch, a tag or a remote.
     *
     * @since 1.0.0
     */
    public const val MAX_NAME_LENGTH: Int = 1_024

    /**
     * The longest revision, such as `main~3` or `v1.0.0..HEAD`.
     *
     * @since 1.0.0
     */
    public const val MAX_REVISION_LENGTH: Int = 1_024

    /**
     * The longest URL of a remote.
     *
     * @since 1.0.0
     */
    public const val MAX_URL_LENGTH: Int = 8_192

    /**
     * The longest key of a configuration value, such as `user.email`.
     *
     * @since 1.0.0
     */
    public const val MAX_CONFIG_KEY_LENGTH: Int = 1_024

    /**
     * The longest value of a configuration key.
     *
     * @since 1.0.0
     */
    public const val MAX_CONFIG_VALUE_LENGTH: Int = 65_536

    /**
     * The longest path of a repository or of a file in it.
     *
     * @since 1.0.0
     */
    public const val MAX_PATH_LENGTH: Int = 4_096

    /**
     * The most paths one operation passes.
     *
     * @since 1.0.0
     */
    public const val MAX_PATHS: Int = 4_096

    /**
     * The longest message of a commit, a tag or a stash, in characters.
     *
     * @since 1.0.0
     */
    public const val MAX_MESSAGE_LENGTH: Int = 1_048_576

    /**
     * The longest name or email of a [com.davils.kommit.core.history.Signature].
     *
     * @since 1.0.0
     */
    public const val MAX_SIGNATURE_LENGTH: Int = 1_024

    /**
     * The most commits one call of [Repository.log] returns.
     *
     * @since 1.0.0
     */
    public const val MAX_LOG_COUNT: Int = 100_000

    /**
     * The deepest history a shallow clone fetches.
     *
     * @since 1.0.0
     */
    public const val MAX_DEPTH: Int = 1_000_000

    /**
     * The longest part of the error output of git that a [GitFailure] keeps as its detail.
     *
     * @since 1.0.0
     */
    public const val MAX_DETAIL_LENGTH: Int = 4_096

    /**
     * The highest index of a stash entry kommit addresses, see [com.davils.kommit.core.stash.StashIndex].
     *
     * @since 1.0.0
     */
    public const val MAX_STASH_INDEX: Int = 100_000

    /**
     * The most commits a history skips before it starts, see [com.davils.kommit.core.history.LogQuery].
     *
     * @since 1.0.0
     */
    public const val MAX_SKIP: Int = 10_000_000

    /**
     * The most lines of context a patch shows around every change.
     *
     * @since 1.0.0
     */
    public const val MAX_CONTEXT_LINES: Int = 10_000

    /**
     * The most bytes of one record that a streamed history reads, such as one commit with its message.
     *
     * @since 1.0.0
     */
    public const val MAX_RECORD_LENGTH: Int = 4 * 1_024 * 1_024

    /**
     * The most commits one cherry-pick or revert applies.
     *
     * @since 1.0.0
     */
    public const val MAX_COMMITS_PER_OPERATION: Int = 1_024
}
