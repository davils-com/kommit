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

/**
 * What [Remotes.push][com.davils.kommit.core.ref.Remotes.push] did to the refs of the remote.
 *
 * @property updates one update per ref, in the order git reported them.
 * @since 1.0.0
 */
public class PushReport internal constructor(
    public val updates: List<RefUpdate>,
) {
    private val fields: List<Any?>
        get() = listOf(updates)

    /**
     * The updates the remote rejected.
     *
     * @since 1.0.0
     */
    public val rejected: List<RefUpdate> get() = updates.filter { update -> update.status == UpdateStatus.Rejected }

    /**
     * Compares every value.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is PushReport && fields == other.fields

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
    override fun toString(): String = "PushReport(updates=${updates.size})"
}
