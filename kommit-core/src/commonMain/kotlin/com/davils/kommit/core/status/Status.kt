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

package com.davils.kommit.core.status

/**
 * The state of a working tree, as [com.davils.kommit.core.Repository.status] reads it.
 *
 * @property branch where the working tree stands.
 * @property entries every file that is staged, changed, untracked or in conflict, in the order git lists them.
 * @since 1.0.0
 */
public class Status internal constructor(
    public val branch: BranchState,
    public val entries: List<StatusEntry>,
) {
    private val fields: List<Any?>
        get() = listOf(branch, entries)

    /**
     * Whether nothing is staged, changed, untracked or in conflict.
     *
     * @since 1.0.0
     */
    public val isClean: Boolean get() = entries.isEmpty()

    /**
     * The entries in conflict, in the order of [entries].
     *
     * @since 1.0.0
     */
    public val conflicts: List<StatusEntry> get() = entries.filter { entry -> entry.conflict != null }

    /**
     * Compares every value.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is Status && fields == other.fields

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
    override fun toString(): String = "Status($branch, entries=${entries.size})"
}
