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

package com.davils.kommit.core.diff

import com.davils.kommit.core.ref.Revision
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder

private const val SUBJECT: String = "diff options"
private const val DEFAULT_CONTEXT_LINES: Int = 3

/**
 * The block of [com.davils.kommit.core.Repository.patch]; every value starts as git's default.
 *
 * A builder is used once: after it was read, every change throws [IllegalStateException]. It is not thread-safe.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class DiffOptionsBuilder internal constructor() : ValidatingBuilder<DiffOptions>() {
    override val subject: String get() = SUBJECT

    /**
     * The old side, or `null`.
     *
     * @since 1.0.0
     */
    public var from: Revision? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The new side, or `null`; needs [from].
     *
     * @since 1.0.0
     */
    public var to: Revision? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Whether the index is the new side instead of the working tree.
     *
     * @since 1.0.0
     */
    public var isStaged: Boolean = false
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Only these paths, relative to the root.
     *
     * @since 1.0.0
     */
    public var paths: List<String> = emptyList()
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * How many unchanged lines surround each change; 3 by default.
     *
     * @since 1.0.0
     */
    public var contextLines: Int = DEFAULT_CONTEXT_LINES
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * How changes of whitespace count.
     *
     * @since 1.0.0
     */
    public var whitespace: Whitespace = Whitespace.Exact
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Whether renames and copies are detected; on by default.
     *
     * @since 1.0.0
     */
    public var isDetectingRenames: Boolean = true
        set(value) {
            checkOpen()
            field = value
        }

    override fun assemble(): DiffOptions = DiffOptions(this)

    /**
     * Returns the name of the type.
     *
     * @return `DiffOptionsBuilder`.
     * @since 1.0.0
     */
    override fun toString(): String = "DiffOptionsBuilder"
}
