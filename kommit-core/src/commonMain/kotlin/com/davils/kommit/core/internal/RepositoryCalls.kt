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

import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.status.Status
import com.davils.kommit.core.transfer.TransferProgress
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.map
import kotlinx.io.bytestring.ByteString

internal class RepositoryCalls(private val root: String, private val runner: GitRunner) {
    suspend fun run(
        arguments: List<String>,
        input: String? = null,
        isNetwork: Boolean = false,
        accepted: Set<Int> = emptySet(),
        variables: Map<String, String> = emptyMap(),
        onProgress: ((TransferProgress) -> Unit)? = null,
    ): Outcome<GitOutput, GitFailure> {
        val request = GitRequest(
            directory = root,
            arguments = arguments,
            input = input,
            isNetwork = isNetwork,
            acceptedExitCodes = accepted,
            variables = variables,
        )
        if (onProgress == null) return runner.run(request)
        return runner.stream(request, onProgress = onProgress)
    }

    suspend fun stream(arguments: List<String>, records: suspend (String) -> Boolean): Outcome<GitOutput, GitFailure> =
        runner.stream(GitRequest(directory = root, arguments = arguments), records = records)

    suspend fun <T : Any> read(arguments: List<String>, parse: (String) -> T?): Outcome<T, GitFailure> =
        run(arguments).flatMap { output -> parsed(parse(output.output)) }

    suspend fun change(
        arguments: List<String>,
        input: String? = null,
        isNetwork: Boolean = false,
    ): Outcome<Unit, GitFailure> = run(arguments = arguments, input = input, isNetwork = isNetwork).map { }

    suspend fun resolved(revision: String): Outcome<ObjectId?, GitFailure> {
        val arguments = listOf("rev-parse", "--verify", "--quiet", END_OF_OPTIONS, revision)
        val resolved = run(arguments, accepted = setOf(MISSING_EXIT_CODE))
        return resolved.flatMap { output -> idOf(output) }
    }

    suspend fun bytes(arguments: List<String>): Outcome<ByteString, GitFailure> =
        run(arguments).map { output -> output.bytes }

    suspend fun status(): Outcome<Status, GitFailure> = read(STATUS_ARGUMENTS, ::parseStatus)

    private fun idOf(output: GitOutput): Outcome<ObjectId?, GitFailure> {
        val id = ObjectId.parseOrNull(output.output.trimEnd(NEWLINE))
        if (id == null && output.exitCode == 0) return Outcome.Failure(GitFailure.Unreadable)
        return Outcome.Success(id)
    }

    private fun <T : Any> parsed(value: T?): Outcome<T, GitFailure> {
        if (value == null) return Outcome.Failure(GitFailure.Unreadable)
        return Outcome.Success(value)
    }
}
