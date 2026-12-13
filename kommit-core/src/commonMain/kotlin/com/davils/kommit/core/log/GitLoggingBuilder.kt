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

package com.davils.kommit.core.log

import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import com.davils.kore.kheck.Logger

private const val SUBJECT: String = "git logging"

/**
 * Declares the logging of a git, for [GitBuilder.logging][com.davils.kommit.core.GitBuilder.logging].
 *
 * The logger is [Logger.None] by default, which writes nothing.
 *
 * A builder is not thread-safe; it is used once, while the git is declared.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class GitLoggingBuilder internal constructor() : ValidatingBuilder<GitLogging>() {
    override val subject: String get() = SUBJECT

    /**
     * The logger the git writes to, usually one the application takes from its kheck engine: [Logger.None] by
     * default.
     *
     * The git makes its child logger `git` once, when it is created, and calls the logger on the coroutine that runs
     * an operation, never under a lock of its own. A logger that throws, even a cancellation, is contained; it never
     * changes the outcome of an operation. As everywhere Kore's `isolated` contains foreign code, a
     * `VirtualMachineError` of the logger is not contained but passed on, and a logger that blocks blocks the
     * operation that writes.
     *
     * @throws IllegalStateException if the builder was evaluated already.
     * @since 1.0.0
     */
    public var logger: Logger = Logger.None
        set(value) {
            checkOpen()
            field = value
        }

    override fun assemble(): GitLogging = GitLogging(logger = logger)
}
