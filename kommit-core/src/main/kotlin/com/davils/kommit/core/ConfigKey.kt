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

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import kotlin.jvm.JvmInline

/**
 * The key of a configuration value of a repository, such as `user.email` or `branch.main.remote`.
 *
 * It is 1 to [GitLimits.MAX_CONFIG_KEY_LENGTH] characters without control characters or spaces, holds a `.` that is
 * neither its first nor its last character and never starts with `-`.
 *
 * @property value the key.
 * @throws IllegalArgumentException if [value] is not a valid key; the message shows it escaped.
 * @since 1.0.0
 */
@JvmInline
public value class ConfigKey(public val value: String) {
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
        private const val INVALID: String =
            "A configuration key is a section and a name joined by a dot, without spaces: "

        /**
         * Returns whether [text] is valid.
         *
         * @param text the text to check.
         * @return `true` if [text] can be the value of a [ConfigKey].
         * @since 1.0.0
         */
        public fun isValid(text: String): Boolean =
            isPlainToken(text, GitLimits.MAX_CONFIG_KEY_LENGTH) && hasInnerDot(text)

        /**
         * Returns the value of [text], or `null` if it is not valid.
         *
         * @param text the text.
         * @return the value, or `null`.
         * @since 1.0.0
         */
        public fun parseOrNull(text: String): ConfigKey? {
            if (!isValid(text)) return null
            return ConfigKey(text)
        }

        private fun hasInnerDot(text: String): Boolean {
            val dot = text.indexOf('.')
            return dot > 0 && text.last() != '.'
        }

        @OptIn(DavilsInternal::class)
        private fun invalidMessage(value: String): String = INVALID + SafeText.quoted(value)
    }
}
