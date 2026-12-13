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

package com.davils.kommit.core.stash

import com.davils.kommit.core.GitLimits
import kotlin.jvm.JvmInline

/**
 * The position of an entry on the stash: `0` for the newest, as git counts in `stash@{0}`.
 *
 * @property value the position, from 0 to [GitLimits.MAX_STASH_INDEX].
 * @throws IllegalArgumentException if [value] lies outside 0 to [GitLimits.MAX_STASH_INDEX].
 * @since 1.0.0
 */
@JvmInline
public value class StashIndex(public val value: Int) {
    init {
        require(value in 0..GitLimits.MAX_STASH_INDEX) { INVALID + value }
    }

    internal val reference: String get() = "stash@{$value}"

    /**
     * Returns the entry as git names it.
     *
     * @return such as `stash@{0}`.
     * @since 1.0.0
     */
    override fun toString(): String = reference

    /**
     * The newest entry.
     *
     * @since 1.0.0
     */
    public companion object {
        private const val INVALID: String = "A stash index lies between 0 and ${GitLimits.MAX_STASH_INDEX}: "

        /**
         * The newest entry, `stash@{0}`.
         *
         * @since 1.0.0
         */
        public val NEWEST: StashIndex = StashIndex(0)
    }
}
