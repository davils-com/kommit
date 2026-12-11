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
 * The URL of a remote repository, such as `https://github.com/davils-com/kommit.git`,
 * `git@github.com:davils-com/kommit.git` or the absolute path of a local repository.
 *
 * It is 1 to [GitLimits.MAX_URL_LENGTH] characters without control characters or spaces and never starts with `-`.
 * The transports `ext::` and `fd::`, which run commands or read file descriptors, are refused; kommit forbids the
 * `ext` protocol to git as well.
 *
 * @property value the URL. It may hold credentials; kommit never shows it in a message.
 * @throws IllegalArgumentException if [value] is not a valid URL; the message shows it escaped.
 * @since 1.0.0
 */
@JvmInline
public value class RemoteUrl(public val value: String) {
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
        private val refused: List<String> = listOf("ext::", "fd::")

        private const val INVALID: String = "A remote URL is 1 to ${GitLimits.MAX_URL_LENGTH} characters without " +
            "spaces, does not start with a dash and uses neither ext:: nor fd::: "

        /**
         * Returns whether [text] is valid.
         *
         * @param text the text to check.
         * @return `true` if [text] can be the value of a [RemoteUrl].
         * @since 1.0.0
         */
        public fun isValid(text: String): Boolean {
            val isTransportAllowed = refused.none { prefix -> text.startsWith(prefix, ignoreCase = true) }
            return isPlainToken(text, GitLimits.MAX_URL_LENGTH) && isTransportAllowed
        }

        /**
         * Returns the value of [text], or `null` if it is not valid.
         *
         * @param text the text.
         * @return the value, or `null`.
         * @since 1.0.0
         */
        public fun parseOrNull(text: String): RemoteUrl? {
            if (!isValid(text)) return null
            return RemoteUrl(text)
        }

        @OptIn(DavilsInternal::class)
        private fun invalidMessage(value: String): String = INVALID + SafeText.quoted(value)
    }
}
