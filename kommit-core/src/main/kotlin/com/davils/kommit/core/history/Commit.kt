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

import com.davils.kommit.core.ref.ObjectId
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

/**
 * A commit, as [com.davils.kommit.core.Repository.log] reads it.
 *
 * @property id the id of the commit.
 * @property parents the ids of its parents: none for a root commit, two or more for a merge.
 * @property author who wrote the change, and when.
 * @property committer who committed it, and when.
 * @property message the full message, without the trailing line break.
 * @since 1.0.0
 */
public class Commit internal constructor(
    public val id: ObjectId,
    public val parents: List<ObjectId>,
    public val author: Identity,
    public val committer: Identity,
    public val message: String,
) {
    private val fields: List<Any?>
        get() = listOf(id, parents, author, committer, message)

    /**
     * The first line of [message].
     *
     * @since 1.0.0
     */
    public val subject: String get() = message.substringBefore('\n')

    /**
     * Compares every value.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Commit && fields == other.fields

    /**
     * Returns the hash of every value.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = fields.hashCode()

    /**
     * Returns the values, every text from git escaped.
     *
     * @return the value.
     * @since 1.0.0
     */
    override fun toString(): String = "Commit($id, parents=${parents.size}, subject=${SafeText.quoted(subject)})"
}
