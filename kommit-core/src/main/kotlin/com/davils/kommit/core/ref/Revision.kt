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

package com.davils.kommit.core.ref

import com.davils.kommit.core.GitLimits
import com.davils.kommit.core.isPlainToken
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import kotlin.jvm.JvmInline

/**
 * A revision that git resolves, such as `HEAD`, `main~3`, `v1.0.0^{commit}` or the range `v1.0.0..HEAD`.
 *
 * It is 1 to [GitLimits.MAX_REVISION_LENGTH] characters without control characters or spaces and never starts with
 * `-`; kommit passes it after `--end-of-options` as well, so git never reads it as an option.
 *
 * @property value the revision.
 * @throws IllegalArgumentException if [value] is not a valid revision; the message shows it escaped.
 * @since 1.0.0
 */
@JvmInline
public value class Revision(public val value: String) {
    init {
        require(isValid(value)) { invalidMessage(value) }
    }

    /**
     * Returns the value.
     *
     * @return the value, which holds no control characters.
     * @since 1.0.0
     */
    override fun toString(): String = value

    /**
     * The check of values.
     *
     * @since 1.0.0
     */
    public companion object {
        private const val INVALID: String = "A revision is 1 to ${GitLimits.MAX_REVISION_LENGTH} characters " +
            "without spaces and does not start with a dash: "

        /**
         * Returns whether [text] is valid.
         *
         * @param text the text to check.
         * @return `true` if [text] can be the value of a [Revision].
         * @since 1.0.0
         */
        public fun isValid(text: String): Boolean = isPlainToken(text, GitLimits.MAX_REVISION_LENGTH)

        /**
         * Returns the value of [text], or `null` if it is not valid.
         *
         * @param text the text.
         * @return the value, or `null`.
         * @since 1.0.0
         */
        public fun parseOrNull(text: String): Revision? {
            if (!isValid(text)) return null
            return Revision(text)
        }

        @OptIn(DavilsInternal::class)
        private fun invalidMessage(value: String): String = INVALID + SafeText.quoted(value)
    }
}
