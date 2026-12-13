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

package com.davils.kommit.core.transfer

private const val NONE: String = "none"

/**
 * How far a clone, fetch, pull or push got, as git reports it while it runs.
 *
 * @property phase the step.
 * @property done how many objects, deltas or files the step has handled.
 * @property total how many the step handles in all, or `null` where git does not say.
 * @property isRemote whether the remote reports the step, not the local git.
 * @property isComplete whether the step is finished.
 * @since 1.0.0
 */
public class TransferProgress internal constructor(
    public val phase: TransferPhase,
    public val done: Long,
    public val total: Long?,
    public val isRemote: Boolean,
    public val isComplete: Boolean,
) {
    private val fields: List<Any?>
        get() = listOf(phase, done, total, isRemote, isComplete)

    /**
     * Compares every value.
     *
     * @param other the value to compare with.
     * @return whether [other] is equal.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is TransferProgress && fields == other.fields

    /**
     * Returns the hash of every value.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = fields.hashCode()

    /**
     * Returns every value.
     *
     * @return the value, such as `TransferProgress(Receiving, 3/12, isRemote=false, isComplete=false)`.
     * @since 1.0.0
     */
    override fun toString(): String =
        "TransferProgress($phase, $done/${total ?: NONE}, isRemote=$isRemote, isComplete=$isComplete)"
}
