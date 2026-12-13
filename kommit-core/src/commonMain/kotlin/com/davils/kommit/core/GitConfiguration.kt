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

@file:OptIn(DavilsInternal::class)

package com.davils.kommit.core

import com.davils.knot.environment.Environment
import com.davils.knot.process.ProcessLimits
import com.davils.kommit.core.log.GitLogging
import com.davils.kommit.core.metrics.GitMetrics
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableSet
import com.davils.kore.core.text.SafeText
import com.davils.kore.core.validation.Validatable
import com.davils.kore.core.validation.ValidationScope
import kotlin.reflect.KProperty
import kotlin.time.Duration

private const val EXECUTABLE_MESSAGE: String = "must be a bare name or an absolute path without NUL"
private const val TIMEOUT_MESSAGE: String = "must be above zero and at most 24 hours"
private const val OUTPUT_LIMIT_MESSAGE: String = "must lie between 1 and ${ProcessLimits.MAX_OUTPUT_LIMIT}"
private const val AUTHORIZATION_MESSAGE: String =
    "must be 1 to ${GitLimits.MAX_URL_LENGTH} characters without control characters"
private val separators: Set<Char> = setOf('/', '\\', ':')

/**
 * How kommit runs git, as [git] built and checked it.
 *
 * @since 1.0.0
 */
public class GitConfiguration internal constructor(builder: GitBuilder) : Validatable {
    /**
     * See [GitBuilder.executable].
     *
     * @since 1.0.0
     */
    public val executable: String = builder.executable

    /**
     * See [GitBuilder.environment].
     *
     * @since 1.0.0
     */
    public val environment: Environment = builder.environment

    /**
     * See [GitBuilder.timeout].
     *
     * @since 1.0.0
     */
    public val timeout: Duration = builder.timeout

    /**
     * See [GitBuilder.networkTimeout].
     *
     * @since 1.0.0
     */
    public val networkTimeout: Duration = builder.networkTimeout

    /**
     * See [GitBuilder.outputLimit].
     *
     * @since 1.0.0
     */
    public val outputLimit: Int = builder.outputLimit

    /**
     * See [GitBuilder.authorization]. No `toString` shows it.
     *
     * @since 1.0.0
     */
    public val authorization: String? = builder.authorization

    /**
     * See [GitBuilder.hooks].
     *
     * @since 1.0.0
     */
    public val hooks: Hooks = builder.hooks

    /**
     * See [GitBuilder.signing].
     *
     * @since 1.0.0
     */
    public val signing: Signing = builder.signing

    /**
     * See [GitBuilder.transports].
     *
     * @since 1.0.0
     */
    public val transports: Set<Transport> = builder.transports.immutableSet()

    /**
     * See [GitBuilder.logging].
     *
     * @since 1.0.0
     */
    public val logging: GitLogging = builder.logging

    /**
     * See [GitBuilder.metrics].
     *
     * @since 1.0.0
     */
    public val metrics: GitMetrics = builder.metrics

    /**
     * Checks the executable, the timeouts, the output limit and the authorization.
     *
     * @since 1.0.0
     */
    override fun ValidationScope.validate() {
        if (!isValidExecutable(executable)) {
            fail(::executable, EXECUTABLE_MESSAGE, GitViolationCodes.INVALID_EXECUTABLE)
        }
        checkTimeout(::timeout, timeout)
        checkTimeout(::networkTimeout, networkTimeout)
        if (outputLimit !in 1..ProcessLimits.MAX_OUTPUT_LIMIT) {
            fail(::outputLimit, OUTPUT_LIMIT_MESSAGE, GitViolationCodes.INVALID_OUTPUT_LIMIT)
        }
        val header = authorization
        val isHeaderValid = header?.let(::isValidAuthorization) != false
        if (!isHeaderValid) fail(::authorization, AUTHORIZATION_MESSAGE, GitViolationCodes.INVALID_AUTHORIZATION)
    }

    /**
     * Returns the executable, escaped, the timeouts, the hooks, the signing, the transports, the logging and the
     * metrics, but never the authorization.
     *
     * @return the configuration.
     * @since 1.0.0
     */
    override fun toString(): String {
        val shownExecutable = SafeText.quoted(executable)
        val shownTransports = transports.sorted().joinToString(prefix = "[", postfix = "]")
        return "GitConfiguration(executable=$shownExecutable, timeout=$timeout, networkTimeout=$networkTimeout, " +
            "authorization=${authorizationShown()}, hooks=$hooks, signing=$signing, transports=$shownTransports, " +
            "logging=$logging, metrics=$metrics)"
    }

    private fun authorizationShown(): String = SafeText.REDACTED.takeIf { authorization != null } ?: "none"

    private fun ValidationScope.checkTimeout(property: KProperty<*>, span: Duration) {
        if (span.isPositive() && span <= ProcessLimits.MAX_TIMEOUT) return
        fail(property, TIMEOUT_MESSAGE, GitViolationCodes.INVALID_TIMEOUT)
    }

    private fun isValidAuthorization(header: String): Boolean =
        isBounded(header, GitLimits.MAX_URL_LENGTH) && header.none(::isControl)

    private fun isValidExecutable(path: String): Boolean {
        val isBare = path.none { character -> character in separators }
        return isValidPath(path) && (isBare || isAbsolutePath(path))
    }
}
