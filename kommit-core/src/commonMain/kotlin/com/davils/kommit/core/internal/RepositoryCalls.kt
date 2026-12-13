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
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.map

internal class RepositoryCalls(private val root: String, private val runner: GitRunner) {
    suspend fun run(
        arguments: List<String>,
        input: String? = null,
        isNetwork: Boolean = false,
        accepted: Set<Int> = emptySet(),
    ): Outcome<GitOutput, GitFailure> {
        val request = GitRequest(
            directory = root,
            arguments = arguments,
            input = input,
            isNetwork = isNetwork,
            acceptedExitCodes = accepted,
        )
        return runner.run(request)
    }

    suspend fun <T : Any> read(arguments: List<String>, parse: (String) -> T?): Outcome<T, GitFailure> =
        run(arguments).flatMap { output -> parsed(parse(output.output)) }

    suspend fun change(
        arguments: List<String>,
        input: String? = null,
        isNetwork: Boolean = false,
    ): Outcome<Unit, GitFailure> = run(arguments = arguments, input = input, isNetwork = isNetwork).map { }

    private fun <T : Any> parsed(value: T?): Outcome<T, GitFailure> {
        if (value == null) return Outcome.Failure(GitFailure.Unreadable)
        return Outcome.Success(value)
    }
}
