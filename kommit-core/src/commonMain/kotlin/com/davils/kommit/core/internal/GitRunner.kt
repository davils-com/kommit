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
import com.davils.knot.environment.environment
import com.davils.knot.process.Command
import com.davils.knot.process.ProcessLauncher
import com.davils.knot.process.ProcessResult
import com.davils.knot.process.command
import com.davils.kommit.core.GitConfiguration
import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.GitVersion
import com.davils.kommit.core.internal.log.GitLog
import com.davils.kommit.core.internal.log.GitMeters
import com.davils.kommit.core.internal.log.LogWriter
import com.davils.kommit.core.transfer.TransferProgress
import com.davils.kore.core.failure.isolated
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.onFailure
import com.davils.kore.core.outcome.onSuccess
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.bytestring.decodeToString
import kotlinx.io.bytestring.encodeToByteString

private const val VERSION: String = "version"

internal class GitRunner(private val configuration: GitConfiguration, private val launcher: ProcessLauncher) {
    private val variables: Environment = gitEnvironment(configuration)
    private val log: GitLog = GitLog(LogWriter(configuration.logging))
    private val meters: GitMeters = GitMeters(configuration.metrics.registry)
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
        checked.onFailure(log::refused)
        return checked.onSuccess { version ->
            supported = version
            log.supported(version)
        }
    }

    suspend fun stream(
        request: GitRequest,
        records: (suspend (String) -> Boolean)? = null,
        onProgress: ((TransferProgress) -> Unit)? = null,
    ): Outcome<GitOutput, GitFailure> {
        val reporter = onProgress?.let { report -> reporterOf(request.subcommand, report) }
        val sink = StreamSink(outputLimit = configuration.outputLimit, records = records, progress = reporter)
        return checked().flatMap { streamed(request, sink) }
    }

    private suspend fun streamed(request: GitRequest, sink: StreamSink): Outcome<GitOutput, GitFailure> {
        val process = launcher.start(commandOf(request))
        var isDrained = false
        try {
            process.output.takeWhile(sink::accept).collect()
            sink.finish()
            isDrained = !sink.isExceeded && !sink.isStopped
        } finally {
            if (!isDrained) withContext(NonCancellable) { process.terminate() }
        }
        val result = process.await()
        val outcome = streamedOutcomeOf(result, request, sink)
        logged(outcome, request.subcommand, result)
        return outcome
    }

    private fun streamedOutcomeOf(
        result: ProcessResult,
        request: GitRequest,
        sink: StreamSink,
    ): Outcome<GitOutput, GitFailure> {
        if (sink.isExceeded) return Outcome.Failure(GitFailure.OutputExceeded)
        val exited = (result as? ProcessResult.Exited)?.let { ended ->
            ProcessResult.Exited(
                exitCode = ended.exitCode,
                output = sink.outputBytes(),
                error = sink.errorBytes(),
                elapsed = ended.elapsed,
            )
        }
        return outcomeOf(exited ?: result, request)
    }

    private fun reporterOf(subcommand: String, onProgress: (TransferProgress) -> Unit): (String) -> Unit {
        var hasFailed = false
        return { line ->
            parseProgress(line)?.let { progress ->
                val reported = isolated { onProgress(progress) }
                if (reported.isFailure && !hasFailed) log.progressFailed(subcommand)
                hasFailed = hasFailed || reported.isFailure
            }
        }
    }

    private suspend fun execute(request: GitRequest): Outcome<GitOutput, GitFailure> {
        val result = launcher.run(commandOf(request))
        val outcome = outcomeOf(result, request)
        logged(outcome, request.subcommand, result)
        return outcome
    }

    private fun commandOf(request: GitRequest): Command = command(configuration.executable) {
        arguments(request.arguments)
        workingDirectory = request.directory
        environment = environmentOf(request)
        input = request.input?.encodeToByteString()
        timeout = configuration.networkTimeout.takeIf { request.isNetwork } ?: configuration.timeout
        outputLimit = configuration.outputLimit
    }

    private fun environmentOf(request: GitRequest): Environment {
        if (request.variables.isEmpty()) return variables
        return environment(variables) {
            request.variables.forEach { [name, value] -> variable(name = name, value = value) }
        }
    }

    private fun logged(outcome: Outcome<GitOutput, GitFailure>, subcommand: String, result: ProcessResult) {
        outcome.onSuccess { output ->
            log.completed(subcommand, output.exitCode, result.elapsed)
            meters.completed(subcommand, result.elapsed)
        }
        outcome.onFailure { failure ->
            log.failed(subcommand, failure, result.elapsed)
            meters.failed(subcommand, failure, result.elapsed)
        }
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
            bytes = result.output,
        )
        val isAccepted = result.isSuccess || result.exitCode in request.acceptedExitCodes
        if (isAccepted) return Outcome.Success(output)
        return Outcome.Failure(classify(output, request.subcommand))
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
