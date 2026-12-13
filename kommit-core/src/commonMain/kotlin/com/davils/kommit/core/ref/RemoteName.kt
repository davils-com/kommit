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
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText
import kotlin.jvm.JvmInline

/**
 * The name of a remote, such as `origin`.
 *
 * It follows the rules of [RefName], at most [GitLimits.MAX_NAME_LENGTH] characters, and holds no `/`.
 *
 * @property value the name.
 * @throws IllegalArgumentException if [value] is not a valid name; the message shows it escaped.
 * @since 1.0.0
 */
@JvmInline
public value class RemoteName(public val value: String) {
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
        private const val INVALID: String = "A remote name follows the rules of a branch name and holds no slash: "

        /**
         * Returns whether [text] is a valid name.
         *
         * @param text the text to check.
         * @return `true` if [text] can be the value of a [RemoteName].
         * @since 1.0.0
         */
        public fun isValid(text: String): Boolean = isValidRefName(text, isSlashAllowed = false)

        /**
         * Returns the name of [text], or `null` if it is not valid.
         *
         * @param text the text of the name.
         * @return the name, or `null`.
         * @since 1.0.0
         */
        public fun parseOrNull(text: String): RemoteName? {
            if (!isValid(text)) return null
            return RemoteName(text)
        }

        @OptIn(DavilsInternal::class)
        private fun invalidMessage(value: String): String = INVALID + SafeText.quoted(value)
    }
}
