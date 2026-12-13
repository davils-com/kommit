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
 * A remote-tracking branch, the copy of a branch of a remote from the last fetch, as
 * [Branches.remoteTracking] reads it.
 *
 * @property remote the remote.
 * @property name the name of the branch on the remote.
 * @property head the commit the branch pointed to at the last fetch.
 * @since 1.0.0
 */
public class RemoteBranch internal constructor(
    public val remote: RemoteName,
    public val name: RefName,
    public val head: ObjectId,
) {
    private val fields: List<Any?>
        get() = listOf(remote, name, head)

    /**
     * Compares every value.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is RemoteBranch && fields == other.fields

    /**
     * Returns the hash of every value.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = fields.hashCode()

    /**
     * Returns the values; names are checked and never need escaping.
     *
     * @return the value, such as `RemoteBranch(origin/main, head=…)`.
     * @since 1.0.0
     */
    override fun toString(): String = "RemoteBranch($remote/$name, head=$head)"
}
