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

import com.davils.kommit.core.history.Identity

private const val NONE: String = "none"

/**
 * A tag, as [com.davils.kommit.core.Repository.tags] reads it.
 *
 * @property name the name of the tag.
 * @property target the object the tag points to; for an annotated tag, the commit behind it.
 * @property isAnnotated whether the tag is an object of its own with a tagger and a message, read by [Tags.message].
 * @property tagger who made an annotated tag and when, or `null` for a lightweight tag or one without a tagger.
 * @since 1.0.0
 */
public class Tag internal constructor(
    public val name: RefName,
    public val target: ObjectId,
    public val isAnnotated: Boolean,
    public val tagger: Identity?,
) {
    private val fields: List<Any?>
        get() = listOf(name, target, isAnnotated, tagger)

    /**
     * Compares every value.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Tag && fields == other.fields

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
    override fun toString(): String = "Tag($name, target=$target, isAnnotated=$isAnnotated, tagger=${tagger ?: NONE})"
}
