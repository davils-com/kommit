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
 * The id of a git object, such as a commit: 40 lower case hex digits in a SHA-1 repository, 64 in a SHA-256 one.
 *
 * @property value the id.
 * @throws IllegalArgumentException if [value] is not a valid id; the message shows it escaped.
 * @since 1.0.0
 */
@JvmInline
public value class ObjectId(public val value: String) {
    init {
        require(isValid(value)) { invalidMessage(value) }
    }

    /**
     * Returns the id.
     *
     * @return the id, which needs no escaping.
     * @since 1.0.0
     */
    override fun toString(): String = value

    /**
     * The check of ids.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The length of a SHA-1 id.
         *
         * @since 1.0.0
         */
        public const val SHA1_LENGTH: Int = 40

        /**
         * The length of a SHA-256 id.
         *
         * @since 1.0.0
         */
        public const val SHA256_LENGTH: Int = 64

        private const val INVALID: String = "An object id is 40 or 64 lower case hex digits: "

        /**
         * Returns whether [text] is a valid id.
         *
         * @param text the text to check.
         * @return `true` if [text] can be the value of an [ObjectId].
         * @since 1.0.0
         */
        public fun isValid(text: String): Boolean {
            val isSized = text.length == SHA1_LENGTH || text.length == SHA256_LENGTH
            return isSized && text.all(::isHexDigit)
        }

        /**
         * Returns the id of [text], or `null` if it is not valid.
         *
         * @param text the text of the id.
         * @return the id, or `null`.
         * @since 1.0.0
         */
        public fun parseOrNull(text: String): ObjectId? {
            if (!isValid(text)) return null
            return ObjectId(text)
        }

        private fun isHexDigit(character: Char): Boolean = character in '0'..'9' || character in 'a'..'f'

        @OptIn(DavilsInternal::class)
        private fun invalidMessage(value: String): String = INVALID + SafeText.quoted(value)
    }
}
