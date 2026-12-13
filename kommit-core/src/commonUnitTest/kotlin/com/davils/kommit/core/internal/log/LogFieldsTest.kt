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

import com.davils.knot.process.StartFailure
import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.GitVersion
import com.davils.kommit.core.fixture.RecordingLogger
import com.davils.kommit.core.log.GitLogging
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.record.LogValue
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlin.time.Duration

private const val DETAIL: String = "detail"
private const val EXIT_CODE: Int = 7

private val failures: List<GitFailure> = listOf(
    GitFailure.NotARepository,
    GitFailure.TimedOut,
    GitFailure.OutputExceeded,
    GitFailure.NothingToCommit,
    GitFailure.Unreadable,
    GitFailure.NotStarted(StartFailure.NotFound),
    GitFailure.UnsupportedVersion(null),
    GitFailure.AuthenticationFailed(DETAIL),
    GitFailure.UnknownRevision(DETAIL),
    GitFailure.AlreadyExists(DETAIL),
    GitFailure.Conflict(DETAIL),
    GitFailure.Rejected(listOf("main", "feature")),
    GitFailure.Failed(exitCode = EXIT_CODE, detail = DETAIL),
)

private fun fieldsOf(failure: GitFailure): Map<String, LogValue> {
    val logger = RecordingLogger()
    GitLog(LogWriter(GitLogging(logger))).failed(command = "status", failure = failure, elapsed = Duration.ZERO)
    return logger.records.single().fields
}

class LogFieldsTest : FunSpec({
    test("every failure has its own kind") {
        failures.map(::kindOf) shouldBe listOf(
            "not_a_repository",
            "timed_out",
            "output_exceeded",
            "nothing_to_commit",
            "unreadable",
            "not_started",
            "unsupported_version",
            "authentication_failed",
            "unknown_revision",
            "already_exists",
            "conflict",
            "rejected",
            "failed",
        )
    }

    test("only failures of the machine or of git itself are warnings") {
        failures.filter { failure -> levelOf(failure) == LogLevel.Warn }.map(::kindOf) shouldBe listOf(
            "timed_out",
            "output_exceeded",
            "unreadable",
            "not_started",
            "unsupported_version",
            "authentication_failed",
            "failed",
        )
    }

    test("a failure shows counts and codes, never its detail") {
        fieldsOf(GitFailure.Failed(exitCode = EXIT_CODE, detail = DETAIL))[EXIT_CODE_KEY] shouldBe
            LogValue.Integer(EXIT_CODE.toLong())
        fieldsOf(GitFailure.Rejected(listOf("main", "feature")))[REJECTED_REFS_KEY] shouldBe LogValue.Integer(2L)
        fieldsOf(GitFailure.UnsupportedVersion(GitVersion(major = 2, minor = 1, patch = 0)))[VERSION_KEY] shouldBe
            LogValue.Text("2.1.0")
        failures.forEach { failure ->
            fieldsOf(failure).values.forEach { value -> value.toString().contains(DETAIL) shouldBe false }
        }
    }
})
