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

package com.davils.kommit.core.stash

import com.davils.kommit.core.ref.ObjectId
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.text.SafeText

/**
 * An entry on the stash, as [Stashes.list] reads it.
 *
 * @property index the position of the entry; `0` for the newest.
 * @property id the commit git saved the changes in.
 * @property message the message of the entry: the one given to [Stashes.push], or the default of git such as
 * `WIP on main: 1a2b3c4 subject`.
 * @since 1.0.0
 */
public class StashEntry internal constructor(
    public val index: StashIndex,
    public val id: ObjectId,
    public val message: String,
) {
    private val fields: List<Any?>
        get() = listOf(index, id, message)

    /**
     * Compares every value.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is StashEntry && fields == other.fields

    /**
     * Returns the hash of every value.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = fields.hashCode()

    /**
     * Returns the values, the message escaped.
     *
     * @return the value.
     * @since 1.0.0
     */
    override fun toString(): String = "StashEntry($index, id=$id, message=${SafeText.quoted(message)})"
}
