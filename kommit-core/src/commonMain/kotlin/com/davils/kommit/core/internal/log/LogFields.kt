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

package com.davils.kommit.core.internal.log

import com.davils.kommit.core.GitFailure
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.record.LogEventBuilder

private const val WORD_SEPARATOR: Char = '_'

internal fun kindOf(failure: GitFailure): String {
    val name = failure::class.simpleName.orEmpty()
    return buildString {
        name.forEachIndexed { index, character ->
            if (character.isUpperCase() && index > 0) append(WORD_SEPARATOR)
            append(character.lowercaseChar())
        }
    }
}

internal fun levelOf(failure: GitFailure): LogLevel = when (failure) {
    GitFailure.TimedOut,
    GitFailure.OutputExceeded,
    GitFailure.Unreadable,
    is GitFailure.NotStarted,
    is GitFailure.UnsupportedVersion,
    is GitFailure.AuthenticationFailed,
    is GitFailure.Failed,
    -> LogLevel.Warn

    GitFailure.NotARepository,
    GitFailure.NothingToCommit,
    GitFailure.NoOperationInProgress,
    is GitFailure.UnknownRevision,
    is GitFailure.AlreadyExists,
    is GitFailure.Conflict,
    is GitFailure.Rejected,
    -> LogLevel.Debug
}

internal fun LogEventBuilder.failureFields(failure: GitFailure) {
    field(name = FAILURE_TYPE_KEY, value = kindOf(failure))
    when (failure) {
        is GitFailure.NotStarted -> field(name = START_FAILURE_KEY, value = failure.reason.name)

        is GitFailure.UnsupportedVersion -> field(name = VERSION_KEY, value = failure.found?.toString())

        is GitFailure.Failed -> field(name = EXIT_CODE_KEY, value = failure.exitCode)

        is GitFailure.Rejected -> field(name = REJECTED_REFS_KEY, value = failure.refs.size)

        GitFailure.NotARepository,
        GitFailure.TimedOut,
        GitFailure.OutputExceeded,
        GitFailure.NothingToCommit,
        GitFailure.Unreadable,
        GitFailure.NoOperationInProgress,
        is GitFailure.AuthenticationFailed,
        is GitFailure.UnknownRevision,
        is GitFailure.AlreadyExists,
        is GitFailure.Conflict,
        -> Unit
    }
}
