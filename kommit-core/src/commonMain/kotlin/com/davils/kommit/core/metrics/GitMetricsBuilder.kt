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

package com.davils.kommit.core.metrics

import com.davils.kollect.core.MeterRegistry
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder

private const val SUBJECT: String = "git metrics"

/**
 * Declares the metrics of a git, for [GitBuilder.metrics][com.davils.kommit.core.GitBuilder.metrics].
 *
 * The registry is `null` by default, which records nothing.
 *
 * A builder is not thread-safe; it is used once, while the git is declared.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class GitMetricsBuilder internal constructor() : ValidatingBuilder<GitMetrics>() {
    override val subject: String get() = SUBJECT

    /**
     * The kollect registry the git records into, or `null` for none.
     *
     * A registry that refuses a family, because it breaks a limit of the registry or clashes with a family of another
     * kind, leaves the git without that family; the git still works. Recording never blocks and never changes the
     * outcome of an operation.
     *
     * @throws IllegalStateException if the builder was evaluated already.
     * @since 1.0.0
     */
    public var registry: MeterRegistry? = null
        set(value) {
            checkOpen()
            field = value
        }

    override fun assemble(): GitMetrics = GitMetrics(registry = registry)

    /**
     * Returns the name of the type.
     *
     * @return `GitMetricsBuilder`.
     * @since 1.0.0
     */
    override fun toString(): String = "GitMetricsBuilder"
}
