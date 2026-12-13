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

package com.davils.kommit.core.merge

import com.davils.kommit.core.ref.ObjectId

/**
 * What a merge, rebase, cherry-pick, revert, pull or the application of a stash entry did.
 *
 * A conflict is an expected result, not a failure: [Conflicted] tells that git stopped half way and waits until the
 * conflicts are resolved and the operation is resumed through [Operations.resume] or aborted through
 * [Operations.abort]. A [GitFailure][com.davils.kommit.core.GitFailure] tells that git refused to start, such as
 * [GitFailure.Conflict][com.davils.kommit.core.GitFailure.Conflict] for local changes the operation would overwrite;
 * then nothing changed.
 *
 * @since 1.0.0
 */
public sealed interface MergeResult {
    /**
     * Nothing changed: the branch already contained what was to be joined.
     *
     * @since 1.0.0
     */
    public data object UpToDate : MergeResult

    /**
     * The changes were applied to the working tree and the index without a new commit, as a stash entry is.
     *
     * @since 1.0.0
     */
    public data object Applied : MergeResult

    /**
     * The branch moved forward to [head] without a new commit.
     *
     * @property head the commit the branch points to now.
     * @since 1.0.0
     */
    public class FastForwarded internal constructor(public val head: ObjectId) : MergeResult {
        /**
         * Compares the head.
         *
         * @param other the value to compare with.
         * @return whether [other] is an equal result.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is FastForwarded && head == other.head

        /**
         * Returns the hash of the head.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = head.hashCode()

        /**
         * Returns the head.
         *
         * @return the result.
         * @since 1.0.0
         */
        override fun toString(): String = "FastForwarded($head)"
    }

    /**
     * Git created new commits, a merge commit or the replayed, picked or reverting ones, and the branch points to the
     * last of them.
     *
     * @property head the commit the branch points to now.
     * @since 1.0.0
     */
    public class Merged internal constructor(public val head: ObjectId) : MergeResult {
        /**
         * Compares the head.
         *
         * @param other the value to compare with.
         * @return whether [other] is an equal result.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Merged && head == other.head

        /**
         * Returns the hash of the head.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = head.hashCode()

        /**
         * Returns the head.
         *
         * @return the result.
         * @since 1.0.0
         */
        override fun toString(): String = "Merged($head)"
    }

    /**
     * Git stopped at conflicts in [paths]. The repository is in the middle of the operation until it is resumed or
     * aborted, see [Operations].
     *
     * @property paths the paths with conflicts, relative to the root, sorted by git.
     * @since 1.0.0
     */
    public class Conflicted internal constructor(public val paths: List<String>) : MergeResult {
        /**
         * Compares the paths.
         *
         * @param other the value to compare with.
         * @return whether [other] is an equal result.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Conflicted && paths == other.paths

        /**
         * Returns the hash of the paths.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = paths.hashCode()

        /**
         * Returns the count of the paths, never the paths.
         *
         * @return the result.
         * @since 1.0.0
         */
        override fun toString(): String = "Conflicted(paths=${paths.size})"
    }
}
