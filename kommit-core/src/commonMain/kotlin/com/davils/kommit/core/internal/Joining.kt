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

package com.davils.kommit.core.internal

import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.merge.MergeResult
import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.transfer.TransferProgress
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.getOrNull
import com.davils.kore.core.outcome.map

private const val HEAD: String = "HEAD^{commit}"
private const val STOPPED_EXIT_CODE: Int = 1
private const val FAST_FORWARD: String = "Fast-forward"

internal class Joining(private val calls: RepositoryCalls) {
    suspend fun join(
        arguments: List<String>,
        input: String? = null,
        isNetwork: Boolean = false,
        onProgress: ((TransferProgress) -> Unit)? = null,
    ): Outcome<MergeResult, GitFailure> = calls.resolved(HEAD).flatMap { before ->
        val ran = calls.run(
            arguments = arguments,
            input = input,
            isNetwork = isNetwork,
            accepted = setOf(STOPPED_EXIT_CODE),
            onProgress = onProgress,
        )
        ran.flatMap { output -> joinedOf(before = before, output = output, subcommand = arguments.first()) }
    }

    suspend fun apply(arguments: List<String>): Outcome<MergeResult, GitFailure> {
        val ran = calls.run(arguments, accepted = setOf(STOPPED_EXIT_CODE))
        return ran.flatMap { output -> appliedOf(output, arguments.first()) }
    }

    private suspend fun joinedOf(
        before: ObjectId?,
        output: GitOutput,
        subcommand: String,
    ): Outcome<MergeResult, GitFailure> {
        if (output.exitCode != 0) return conflictedOf(output, subcommand)
        return calls.resolved(HEAD).map { after -> movedOf(before, after, output) }
    }

    private suspend fun appliedOf(output: GitOutput, subcommand: String): Outcome<MergeResult, GitFailure> {
        if (output.exitCode != 0) return conflictedOf(output, subcommand)
        return Outcome.Success(MergeResult.Applied)
    }

    private suspend fun conflictedOf(output: GitOutput, subcommand: String): Outcome<MergeResult, GitFailure> {
        val status = calls.status().getOrNull()
        val conflicts = status?.conflicts.orEmpty()
        if (conflicts.isEmpty()) return Outcome.Failure(classify(output, subcommand))
        val paths = conflicts.map { entry -> entry.path }
        return Outcome.Success(MergeResult.Conflicted(paths.immutableList()))
    }

    private fun movedOf(before: ObjectId?, after: ObjectId?, output: GitOutput): MergeResult {
        if (after == null || after == before) return MergeResult.UpToDate
        val lines = linesOf(output.output) + linesOf(output.error)
        val isFastForward = lines.any { line -> line.startsWith(FAST_FORWARD) }
        return MergeResult.FastForwarded(after).takeIf { isFastForward } ?: MergeResult.Merged(after)
    }
}
