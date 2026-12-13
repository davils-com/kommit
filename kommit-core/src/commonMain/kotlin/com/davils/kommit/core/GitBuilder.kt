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

package com.davils.kommit.core

import com.davils.knot.environment.Environment
import com.davils.kommit.core.log.GitLogging
import com.davils.kommit.core.log.GitLoggingBuilder
import com.davils.kommit.core.metrics.GitMetrics
import com.davils.kommit.core.metrics.GitMetricsBuilder
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.dsl.ValidatingBuilder
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

private const val SUBJECT: String = "git"

/**
 * Declares how kommit runs git, for [git]: the executable, the environment, the timeouts, the output limit, an
 * optional authorization for remotes over HTTP, the hooks, the signing, the transports and the logging.
 *
 * A builder is not thread-safe; it is evaluated once.
 *
 * @since 1.0.0
 */
@DavilsDsl
public class GitBuilder internal constructor() : ValidatingBuilder<GitConfiguration>() {
    internal var logging: GitLogging = GitLogging.None
    internal var metrics: GitMetrics = GitMetrics.None

    override val subject: String get() = SUBJECT

    /**
     * The git executable: a bare name looked up on the `PATH` of [environment], or an absolute path; `git` by default.
     *
     * @since 1.0.0
     */
    public var executable: String = DEFAULT_EXECUTABLE
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The environment git starts from; [Environment.SYSTEM] by default, so that git finds its configuration, the
     * credential helpers and the SSH agent of the user. kommit removes every variable that would redirect git to
     * another repository, index, configuration or program, and adds its own settings on top, see [git].
     *
     * @since 1.0.0
     */
    public var environment: Environment = Environment.SYSTEM
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * How long a local operation may run; 1 minute by default.
     *
     * @since 1.0.0
     */
    public var timeout: Duration = DEFAULT_TIMEOUT
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * How long an operation that talks to a remote may run: clone, fetch, pull and push; 10 minutes by default.
     *
     * @since 1.0.0
     */
    public var networkTimeout: Duration = DEFAULT_NETWORK_TIMEOUT
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The most bytes git may write per operation before it is ended; 64 MiB by default. A history or a diff that is
     * larger fails as [GitFailure.OutputExceeded].
     *
     * @since 1.0.0
     */
    public var outputLimit: Int = DEFAULT_OUTPUT_LIMIT
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The value of an `Authorization` header that git sends to remotes over HTTP, such as `Bearer <token>`, or `null`
     * to rely on the credential helpers of the user. It reaches git through its environment, never through its
     * arguments, so other users of the machine cannot read it from the list of processes; no `toString` shows it.
     *
     * @since 1.0.0
     */
    public var authorization: String? = null
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Whether git runs the hooks of a repository; [Hooks.Enabled] by default, as the installed git does. Disable them
     * for repositories from untrusted sources.
     *
     * @since 1.0.0
     */
    public var hooks: Hooks = Hooks.Enabled
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * Whether git signs the commits and tags kommit creates; [Signing.User] by default, as the configuration of the
     * user says.
     *
     * @since 1.0.0
     */
    public var signing: Signing = Signing.User
        set(value) {
            checkOpen()
            field = value
        }

    /**
     * The transports git may use to reach a remote; every [Transport] by default. Every other transport, `ext`
     * included, is refused before git connects. A server that redirects to a transport outside the set fails, too.
     *
     * @since 1.0.0
     */
    public var transports: Set<Transport> = Transport.entries.toSet()
        set(value) {
            checkOpen()
            field = value.toSet()
        }

    /**
     * Declares the logging of the git: the kheck logger it writes structured records to. Without this block the git
     * logs nothing. A second block is reported as
     * [ViolationCode.DUPLICATE][com.davils.kore.core.validation.violation.ViolationCode.DUPLICATE] and not run.
     *
     * @param block declares the logger.
     * @throws IllegalStateException if the builder was evaluated already.
     * @since 1.0.0
     */
    public fun logging(block: GitLoggingBuilder.() -> Unit) {
        val declared = nested(builder = GitLoggingBuilder(), property = ::logging, block = block) ?: return
        logging = declared
    }

    /**
     * Declares the metrics of the git: the kollect registry it records the duration and the failures of its commands
     * into. Without this block the git records nothing. A second block is reported as
     * [ViolationCode.DUPLICATE][com.davils.kore.core.validation.violation.ViolationCode.DUPLICATE] and not run.
     *
     * @param block declares the registry.
     * @throws IllegalStateException if the builder was evaluated already.
     * @since 1.0.0
     */
    public fun metrics(block: GitMetricsBuilder.() -> Unit) {
        val declared = nested(builder = GitMetricsBuilder(), property = ::metrics, block = block) ?: return
        metrics = declared
    }

    override fun assemble(): GitConfiguration = GitConfiguration(this)

    /**
     * The defaults of git.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The default [executable].
         *
         * @since 1.0.0
         */
        public const val DEFAULT_EXECUTABLE: String = "git"

        /**
         * The default [outputLimit]: 64 MiB.
         *
         * @since 1.0.0
         */
        public const val DEFAULT_OUTPUT_LIMIT: Int = 64 * 1_024 * 1_024

        /**
         * The default [timeout].
         *
         * @since 1.0.0
         */
        public val DEFAULT_TIMEOUT: Duration = 1.minutes

        /**
         * The default [networkTimeout].
         *
         * @since 1.0.0
         */
        public val DEFAULT_NETWORK_TIMEOUT: Duration = 10.minutes
    }
}
