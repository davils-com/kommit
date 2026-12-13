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
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope

/**
 * The metrics of a [Git][com.davils.kommit.core.Git], as [GitMetricsBuilder] declares them.
 *
 * A git with a registry declares two families in it, once, when it is created:
 *
 * - `kommit.git.command.duration`, a timer in seconds with the labels `command` and `outcome`, `success` or `failure`,
 *   recorded for every git command that ended.
 * - `kommit.git.command.failures`, a counter with the labels `command` and `kind`, the kind of the
 *   [GitFailure][com.davils.kommit.core.GitFailure] in snake case, such as `timed_out`.
 *
 * As in the logs, `command` is the git subcommand kommit runs, a constant of kommit such as `status` or `push`. A label
 * never carries arguments, paths, URLs, the authorization, messages or what git writes, so the number of series stays
 * small and no secret reaches a metric. Several gits may share one registry: they record into the same families.
 *
 * @property registry the registry of the application, or `null` for no metrics.
 * @since 1.0.0
 */
public class GitMetrics internal constructor(public val registry: MeterRegistry?) : Validatable {
    /**
     * Checks nothing: every registry is valid.
     *
     * @receiver the validation that collects the violations.
     * @since 1.0.0
     */
    override fun ValidationScope.validate(): Unit = Unit

    /**
     * Tells whether [other] holds the same registry.
     *
     * @param other the object to compare with.
     * @return true if [other] holds the same registry.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is GitMetrics && registry === other.registry

    /**
     * Returns a hash consistent with [equals].
     *
     * @return the hash.
     * @since 1.0.0
     */
    override fun hashCode(): Int = registry?.hashCode() ?: 0

    /**
     * Shows whether a registry is set, never its content.
     *
     * @return the settings as text.
     * @since 1.0.0
     */
    override fun toString(): String = "GitMetrics(registry=${SET.takeIf { registry != null } ?: NONE})"

    /**
     * The metrics of a git that declares none.
     *
     * @since 1.0.0
     */
    public companion object {
        private const val SET: String = "set"
        private const val NONE: String = "none"

        /**
         * The metrics of a git that declares none: it records nothing.
         *
         * @since 1.0.0
         */
        public val None: GitMetrics = GitMetrics(registry = null)
    }
}
