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

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import kotlin.jvm.JvmInline

/**
 * The short name of a branch or a tag, such as `main` or `release/1.0`.
 *
 * It follows `git check-ref-format --branch`: no control characters, spaces or any of `~^:?*[\`, no `..`, `@{` or
 * `//`, no leading `-`, no leading or trailing `/`, no trailing `.`, no component that starts with `.` or ends with
 * `.lock`, not `@` alone, and at most [GitLimits.MAX_NAME_LENGTH][com.davils.kommit.core.GitLimits.MAX_NAME_LENGTH]
 * characters. As it never starts with `-`, git never reads it as an option.
 *
 * @property value the name.
 * @throws IllegalArgumentException if [value] is not a valid name; the message shows it escaped.
 * @since 1.0.0
 */
@JvmInline
public value class RefName(public val value: String) {
    init {
        require(isValid(value)) { invalidMessage(value) }
    }

    /**
     * Returns the name.
     *
     * @return the name, which holds no control characters.
     * @since 1.0.0
     */
    override fun toString(): String = value

    /**
     * The check of names.
     *
     * @since 1.0.0
     */
    public companion object {
        private const val INVALID: String = "A branch or tag name follows the rules of git check-ref-format: "

        /**
         * Returns whether [text] is a valid name.
         *
         * @param text the text to check.
         * @return `true` if [text] can be the value of a [RefName].
         * @since 1.0.0
         */
        public fun isValid(text: String): Boolean = isValidRefName(text, isSlashAllowed = true)

        /**
         * Returns the name of [text], or `null` if it is not valid.
         *
         * @param text the text of the name.
         * @return the name, or `null`.
         * @since 1.0.0
         */
        public fun parseOrNull(text: String): RefName? {
            if (!isValid(text)) return null
            return RefName(text)
        }

        @OptIn(DavilsInternal::class)
        private fun invalidMessage(value: String): String = INVALID + SafeText.quoted(value)
    }
}
