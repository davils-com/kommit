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

package com.davils.kommit.core.internal

import com.davils.knot.environment.Environment
import com.davils.knot.process.ProcessLauncher
import com.davils.knot.process.ProcessResult
import com.davils.knot.process.command
import com.davils.kommit.core.GitConfiguration
import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.GitVersion
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.onSuccess
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.bytestring.decodeToString
import kotlinx.io.bytestring.encodeToByteString

private const val VERSION: String = "version"

internal class GitRunner(private val configuration: GitConfiguration, private val launcher: ProcessLauncher) {
    private val variables: Environment = gitEnvironment(configuration.environment, configuration.authorization)
    private val lock: Mutex = Mutex()
    private var supported: GitVersion? = null

    suspend fun version(): Outcome<GitVersion, GitFailure> {
        val request = GitRequest(directory = null, arguments = listOf(VERSION))
        return execute(request).flatMap(::versionOf)
    }

    suspend fun run(request: GitRequest): Outcome<GitOutput, GitFailure> = checked().flatMap { execute(request) }

    private suspend fun checked(): Outcome<GitVersion, GitFailure> = lock.withLock {
        val known = supported?.let { version -> Outcome.Success(version) }
        known ?: probe()
    }

    private suspend fun probe(): Outcome<GitVersion, GitFailure> {
        val checked = version().flatMap(::supportedOf)
        return checked.onSuccess { version -> supported = version }
    }

    private suspend fun execute(request: GitRequest): Outcome<GitOutput, GitFailure> {
        val command = command(configuration.executable) {
            arguments(request.arguments)
            workingDirectory = request.directory
            environment = variables
            input = request.input?.encodeToByteString()
            timeout = configuration.networkTimeout.takeIf { request.isNetwork } ?: configuration.timeout
            outputLimit = configuration.outputLimit
        }
        return outcomeOf(launcher.run(command), request)
    }

    private fun outcomeOf(result: ProcessResult, request: GitRequest): Outcome<GitOutput, GitFailure> = when (result) {
        is ProcessResult.Exited -> exitedOf(result, request)
        is ProcessResult.TimedOut -> Outcome.Failure(GitFailure.TimedOut)
        is ProcessResult.OutputExceeded -> Outcome.Failure(GitFailure.OutputExceeded)
        is ProcessResult.NotStarted -> Outcome.Failure(GitFailure.NotStarted(result.reason))
    }

    private fun exitedOf(result: ProcessResult.Exited, request: GitRequest): Outcome<GitOutput, GitFailure> {
        val output = GitOutput(
            exitCode = result.exitCode,
            output = result.output.decodeToString(),
            error = result.error.decodeToString(),
        )
        val isAccepted = result.isSuccess || result.exitCode in request.acceptedExitCodes
        if (isAccepted) return Outcome.Success(output)
        return Outcome.Failure(classify(output))
    }

    private fun versionOf(output: GitOutput): Outcome<GitVersion, GitFailure> {
        val version = parseVersion(output.output) ?: return Outcome.Failure(GitFailure.UnsupportedVersion(null))
        return Outcome.Success(version)
    }

    private fun supportedOf(version: GitVersion): Outcome<GitVersion, GitFailure> {
        if (version < GitVersion.MINIMUM) return Outcome.Failure(GitFailure.UnsupportedVersion(version))
        return Outcome.Success(version)
    }
}
