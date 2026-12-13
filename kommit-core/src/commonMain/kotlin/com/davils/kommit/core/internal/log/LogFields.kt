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

private const val NOT_A_REPOSITORY: String = "not_a_repository"
private const val TIMED_OUT: String = "timed_out"
private const val OUTPUT_EXCEEDED: String = "output_exceeded"
private const val NOTHING_TO_COMMIT: String = "nothing_to_commit"
private const val UNREADABLE: String = "unreadable"
private const val NOT_STARTED: String = "not_started"
private const val UNSUPPORTED_VERSION: String = "unsupported_version"
private const val AUTHENTICATION_FAILED: String = "authentication_failed"
private const val UNKNOWN_REVISION: String = "unknown_revision"
private const val ALREADY_EXISTS: String = "already_exists"
private const val CONFLICT: String = "conflict"
private const val REJECTED: String = "rejected"
private const val FAILED: String = "failed"

internal fun kindOf(failure: GitFailure): String = when (failure) {
    GitFailure.NotARepository -> NOT_A_REPOSITORY
    GitFailure.TimedOut -> TIMED_OUT
    GitFailure.OutputExceeded -> OUTPUT_EXCEEDED
    GitFailure.NothingToCommit -> NOTHING_TO_COMMIT
    GitFailure.Unreadable -> UNREADABLE
    is GitFailure.NotStarted -> NOT_STARTED
    is GitFailure.UnsupportedVersion -> UNSUPPORTED_VERSION
    is GitFailure.AuthenticationFailed -> AUTHENTICATION_FAILED
    is GitFailure.UnknownRevision -> UNKNOWN_REVISION
    is GitFailure.AlreadyExists -> ALREADY_EXISTS
    is GitFailure.Conflict -> CONFLICT
    is GitFailure.Rejected -> REJECTED
    is GitFailure.Failed -> FAILED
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
        is GitFailure.AuthenticationFailed,
        is GitFailure.UnknownRevision,
        is GitFailure.AlreadyExists,
        is GitFailure.Conflict,
        -> Unit
    }
}
