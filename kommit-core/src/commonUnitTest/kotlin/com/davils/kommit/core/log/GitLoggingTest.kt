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

package com.davils.kommit.core.log

import com.davils.knot.process.ProcessResult
import com.davils.knot.process.StartFailure
import com.davils.knot.testing.ScriptedLauncher
import com.davils.knot.testing.TestProcessResults
import com.davils.kommit.core.Git
import com.davils.kommit.core.GitBuilder
import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.fixture.CURRENT_VERSION
import com.davils.kommit.core.fixture.RecordingLogger
import com.davils.kommit.core.fixture.SECRET_URL
import com.davils.kommit.core.git
import com.davils.kommit.core.ref.RemoteUrl
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.validation.report.ValidationException
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.Logger
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.inspectors.forAll
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import kotlin.time.Duration

private const val GIT: String = "git"
private const val ROOT: String = "/repo"
private const val VERSION: String = "version"
private const val SECRET: String = "secret"
private const val TOKEN: String = "Bearer secret-token"
private const val FATAL: Int = 128
private const val REV_PARSE: String = "rev-parse"
private const val STATUS: String = "status"
private const val SUPPORTED: String = "The installed git was checked and is supported"
private const val REFUSED: String = "The installed git cannot be used"
private const val COMPLETED: String = "A git command completed"
private const val FAILED: String = "A git command failed"
private const val CHILD_LOGGER: String = "app.git"
private const val COMMAND_KEY: String = "kommit.git.command"
private const val EXIT_CODE_KEY: String = "kommit.git.exit_code"
private const val ELAPSED_KEY: String = "kommit.git.elapsed"
private const val VERSION_KEY: String = "kommit.git.version"
private const val MINIMUM_VERSION_KEY: String = "kommit.git.minimum_version"
private const val START_FAILURE_KEY: String = "kommit.git.start_failure"
private const val FAILURE_TYPE_KEY: String = "error.type"

private fun scripted(version: String = "git version 2.47.1"): ScriptedLauncher {
    val launcher = ScriptedLauncher(fallback = TestProcessResults.exited())
    launcher.on(GIT, VERSION, result = TestProcessResults.exited(output = version))
    val bare = TestProcessResults.exited(output = "false\n/repo/.git\n")
    launcher.on(GIT, REV_PARSE, "--is-bare-repository", result = bare)
    launcher.on(GIT, REV_PARSE, "--show-toplevel", result = TestProcessResults.exited(output = "$ROOT\n"))
    val notRepository = TestProcessResults.exited(exitCode = FATAL, error = "fatal: not a git repository")
    launcher.on(GIT, STATUS, result = notRepository)
    return launcher
}

private fun logged(launcher: ScriptedLauncher, logger: Logger, block: GitBuilder.() -> Unit = {}): Git = git(launcher) {
    logging { this.logger = logger }
    block()
}

class GitLoggingTest : FunSpec({
    context("the settings") {
        test("log nothing by default and show the name of the logger") {
            val git = git(scripted())

            git.configuration.logging shouldBe GitLogging.None
            GitLogging.None.logger shouldBe Logger.None
            GitLogging.None.toString() shouldBe "GitLogging(logger=none)"
            git.configuration.toString() shouldNotContain SECRET
        }

        test("compare by their logger") {
            val logger = RecordingLogger()
            val first = logged(scripted(), logger).configuration.logging
            val second = logged(scripted(), logger).configuration.logging

            first shouldBe second
            first.hashCode() shouldBe second.hashCode()
            (first == GitLogging.None) shouldBe false
            first.toString() shouldBe "GitLogging(logger=app)"
        }

        test("refuse a second logging block") {
            shouldThrow<ValidationException> {
                git(scripted()) {
                    logging { logger = RecordingLogger() }
                    logging { logger = RecordingLogger() }
                }
            }
        }
    }

    context("the version") {
        test("is logged at Info once it is supported") {
            val logger = RecordingLogger()
            val git = logged(scripted(), logger)

            git.open(ROOT)
            git.open(ROOT)

            val record = logger.single(SUPPORTED)
            record.level shouldBe LogLevel.Info
            record.logger shouldBe CHILD_LOGGER
            record.text(VERSION_KEY) shouldBe "2.47.1"
            record.text(MINIMUM_VERSION_KEY) shouldBe "2.38.0"
        }

        test("is logged at Error when git is too old") {
            val logger = RecordingLogger()

            logged(scripted(version = "git version 2.30.0"), logger).open(ROOT)

            val record = logger.single(REFUSED)
            record.level shouldBe LogLevel.Error
            record.text(FAILURE_TYPE_KEY) shouldBe "unsupported_version"
            record.text(VERSION_KEY) shouldBe "2.30.0"
        }

        test("is logged at Error when git cannot start") {
            val logger = RecordingLogger()

            logged(ScriptedLauncher(), logger).open(ROOT)

            val record = logger.single(REFUSED)
            record.text(FAILURE_TYPE_KEY) shouldBe "not_started"
            record.text(START_FAILURE_KEY) shouldBe StartFailure.NotFound.name
        }
    }

    context("a command") {
        test("that completes is logged at Debug with its subcommand, exit code and time") {
            val logger = RecordingLogger()

            logged(scripted(), logger).open(ROOT)

            val records = logger.of(COMPLETED)
            records.map { record -> record.text(COMMAND_KEY) } shouldBe listOf(VERSION, REV_PARSE, REV_PARSE)
            records.forAll { record ->
                record.level shouldBe LogLevel.Debug
                record.number(EXIT_CODE_KEY) shouldBe 0L
                record.fields.containsKey(ELAPSED_KEY) shouldBe true
            }
        }

        test("that fails as expected is logged at Debug with the kind of the failure") {
            val logger = RecordingLogger()
            val repository = (logged(scripted(), logger).open(ROOT) as Outcome.Success).value

            repository.status() shouldBe Outcome.Failure(GitFailure.NotARepository)

            val record = logger.single(FAILED)
            record.level shouldBe LogLevel.Debug
            record.text(COMMAND_KEY) shouldBe STATUS
            record.text(FAILURE_TYPE_KEY) shouldBe "not_a_repository"
        }

        test("that runs out of time or output is logged at Warn") {
            val logger = RecordingLogger()
            val exceeded = ProcessResult.OutputExceeded(limit = 1, elapsed = Duration.ZERO)

            logged(ScriptedLauncher(TestProcessResults.timedOut()), logger).version()
            logged(ScriptedLauncher(exceeded), logger).version()

            logger.of(FAILED).map { record -> record.level to record.text(FAILURE_TYPE_KEY) } shouldBe listOf(
                LogLevel.Warn to "timed_out",
                LogLevel.Warn to "output_exceeded",
            )
        }
    }

    context("the records") {
        test("never carry the authorization, a URL, a path or what git writes") {
            val logger = RecordingLogger()
            val launcher = scripted()
            launcher.on(GIT, "clone", result = TestProcessResults.exited(exitCode = FATAL, error = "fatal: $SECRET"))
            val git = logged(launcher, logger) { authorization = TOKEN }

            git.clone(RemoteUrl(SECRET_URL), "/target")
            git.open(ROOT)

            logger.records.isEmpty() shouldBe false
            logger.records.forAll { record ->
                record.message shouldNotContain SECRET
                record.fields.values.forAll { value ->
                    value.toString() shouldNotContain SECRET
                    value.toString() shouldNotContain ROOT
                }
            }
        }

        test("a failing logger never changes the outcome") {
            val logger = RecordingLogger(failure = { IllegalStateException("broken") })
            val git = logged(scripted(), logger)

            (git.open(ROOT) is Outcome.Success) shouldBe true
            git.version() shouldBe Outcome.Success(CURRENT_VERSION)
        }
    }
})
