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

import com.davils.kore.core.failure.isolated
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import com.davils.kore.kheck.Logger

/**
 * The logging of a [Git][com.davils.kommit.core.Git], as [GitLoggingBuilder] declares it.
 *
 * A git writes what happens to the child `git` of [logger]: the check of the installed version, every command that
 * completes and every command that fails. Messages are constant sentences. A record names the git subcommand kommit
 * runs, such as `status` or `push`, its exit code, how long it took and the kind of a failure. It never carries the
 * arguments, the paths, the URLs, the authorization, the messages, the environment or what git writes, because any
 * of them may hold secrets or personal data.
 *
 * @property logger the logger of the git; [Logger.None] writes nothing.
 * @since 1.0.0
 */
public class GitLogging internal constructor(public val logger: Logger) : Validatable {
    private val loggerName: String
        get() = NONE.takeIf { logger === Logger.None } ?: isolated { logger.name.toString() }.getOrDefault(UNNAMED)

    /**
     * Checks nothing: every logger is valid.
     *
     * @receiver the validation that collects the violations.
     * @since 1.0.0
     */
    override fun ValidationScope.validate(): Unit = Unit

    /**
     * Tells whether [other] holds the same logger.
     *
     * @param other the object to compare with.
     * @return true if [other] holds the same logger.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean = other is GitLogging && logger == other.logger

    /**
     * Returns a hash consistent with [equals].
     *
     * @return the hash.
     * @since 1.0.0
     */
    override fun hashCode(): Int = logger.hashCode()

    /**
     * Shows the name of the logger, `none` for [Logger.None], or `?` if the logger cannot tell its name.
     *
     * @return the settings as text.
     * @since 1.0.0
     */
    override fun toString(): String = "GitLogging(logger=$loggerName)"

    /**
     * The logging of a git that declares none.
     *
     * @since 1.0.0
     */
    public companion object {
        private const val UNNAMED: String = "?"
        private const val NONE: String = "none"

        /**
         * The logging of a git that declares none: it writes nothing.
         *
         * @since 1.0.0
         */
        public val None: GitLogging = GitLogging(logger = Logger.None)
    }
}
