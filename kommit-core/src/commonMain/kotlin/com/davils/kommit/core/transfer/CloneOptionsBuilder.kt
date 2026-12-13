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

import com.davils.kommit.core.ref.RefName
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder

private const val SUBJECT: String = "clone options"

/**
 * The block of [com.davils.kommit.core.Git.clone]; every value starts as git's default.
 *
 * A builder is used once: after it was read, every change throws [IllegalStateException]. It is not thread-safe.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class CloneOptionsBuilder internal constructor() : ValidatingBuilder<CloneOptions>() {
    override val subject: String get() = SUBJECT

    /**
     * The branch to check out, or `null` for the default branch of the remote.
     *
     * @since 1.0.0
     */
    public var branch: RefName? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * How many commits of history to fetch, or `null` for all of it.
     *
     * @since 1.0.0
     */
    public var depth: Int? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Whether the clone has no working tree.
     *
     * @since 1.0.0
     */
    public var isBare: Boolean = false
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Whether only the history of one branch is fetched.
     *
     * @since 1.0.0
     */
    public var isSingleBranch: Boolean = false
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * What a partial clone leaves on the remote, or `null` for a full clone.
     *
     * @since 1.0.0
     */
    public var filter: CloneFilter? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Whether the submodules are cloned as well.
     *
     * @since 1.0.0
     */
    public var isRecursingSubmodules: Boolean = false
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Receives the progress of the clone while it runs, on the coroutine that reads the output of git, so it must
     * return quickly. A callback that throws is contained and logged at Warn; the clone goes on.
     *
     * @since 1.0.0
     */
    public var onProgress: ((TransferProgress) -> Unit)? = null
        set(value) {
            checkOpen()
            field = value
        }

    override fun assemble(): CloneOptions = CloneOptions(this)

    /**
     * Returns the name of the type.
     *
     * @return `CloneOptionsBuilder`.
     * @since 1.0.0
     */
    override fun toString(): String = "CloneOptionsBuilder"
}
