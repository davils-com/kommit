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

@file:OptIn(DavilsInternal::class)

package com.davils.kommit.core.history

import com.davils.kommit.core.GitLimits
import com.davils.kommit.core.isBounded
import com.davils.kommit.core.isControl
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

private const val INVALID: String = "A name and an email are 1 to ${GitLimits.MAX_SIGNATURE_LENGTH} characters " +
    "without control characters or angle brackets"
private val forbidden: Set<Char> = setOf('<', '>')

/**
 * Who a commit is recorded for, such as `Ada Lovelace <ada@example.com>`.
 *
 * @property name the name, 1 to [GitLimits.MAX_SIGNATURE_LENGTH] characters without control characters, `<` or `>`.
 * @property email the email, under the same rules.
 * @throws IllegalArgumentException if [name] or [email] breaks the rules; the message never shows them.
 * @since 1.0.0
 */
public class Signature(public val name: String, public val email: String) {
    init {
        require(isValidPart(name) && isValidPart(email)) { INVALID }
    }

    /**
     * Compares the name and the email.
     *
     * @param other the value to compare with.
     * @return whether [other] is an equal signature.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Signature && name == other.name && email == other.email

    /**
     * Returns the hash of the name and the email.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = HASH_FACTOR * name.hashCode() + email.hashCode()

    /**
     * Returns the name and the email, escaped.
     *
     * @return the signature.
     * @since 1.0.0
     */
    override fun toString(): String = "Signature(${SafeText.quoted(name)}, ${SafeText.quoted(email)})"

    internal fun toArgument(): String = "$name <$email>"

    private companion object {
        const val HASH_FACTOR: Int = 31

        fun isValidPart(text: String): Boolean {
            val isClean = text.none { character -> isControl(character) || character in forbidden }
            return isBounded(text, GitLimits.MAX_SIGNATURE_LENGTH) && isClean
        }
    }
}
