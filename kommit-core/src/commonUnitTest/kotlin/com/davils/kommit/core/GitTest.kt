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

package com.davils.kommit.core

import com.davils.knot.environment.Environment
import com.davils.knot.environment.environment
import com.davils.knot.process.ProcessResult
import com.davils.knot.process.StartFailure
import com.davils.knot.testing.ScriptedLauncher
import com.davils.knot.testing.TestProcessResults
import com.davils.kommit.core.fixture.CURRENT_VERSION
import com.davils.kommit.core.fixture.OLD_VERSION
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.ref.RemoteUrl
import com.davils.kommit.core.ref.Revision
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.getOrNull
import com.davils.kore.core.validation.report.ValidationException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

private const val GIT: String = "git"
private const val ROOT: String = "/repo"
private const val TOKEN: String = "Bearer secret-token"
private const val VERSION: String = "version"
private const val STATUS: String = "status"
private const val REV_PARSE: String = "rev-parse"
private const val URL: String = "https://example.com/a.git"
private const val BARE: String = "/srv/a.git"
private const val FATAL: Int = 128

class GitTest : FunSpec({
    context(VERSION) {
        test("is read, checked once and refused when too old") {
            val launcher = scripted(version = "git version 2.47.1")
            val git = git(launcher)

            git.version() shouldBe Outcome.Success(CURRENT_VERSION)
            git.open(ROOT).getOrNull()?.root shouldBe ROOT
            git.open(ROOT).getOrNull()?.isBare shouldBe false
            launcher.commands.count { command -> command.arguments == listOf(VERSION) } shouldBe 2
            git(scripted(version = "git version $OLD_VERSION")).open(ROOT) shouldBe
                Outcome.Failure(GitFailure.UnsupportedVersion(OLD_VERSION))
            git(scripted(version = "garbage")).open(ROOT) shouldBe Outcome.Failure(GitFailure.UnsupportedVersion(null))
        }

        test("tells that git is missing, hangs or floods") {
            git(ScriptedLauncher()).version() shouldBe Outcome.Failure(GitFailure.NotStarted(StartFailure.NotFound))
            git(ScriptedLauncher(TestProcessResults.timedOut())).version() shouldBe Outcome.Failure(GitFailure.TimedOut)
            git(ScriptedLauncher(ProcessResult.OutputExceeded(limit = 1, elapsed = Duration.ZERO))).version() shouldBe
                Outcome.Failure(GitFailure.OutputExceeded)
        }
    }

    context("commands") {
        test("run with a hardened environment and the authorization outside the arguments") {
            val launcher = scripted()
            val base = environment {
                variable(name = "GIT_DIR", value = "/elsewhere")
                variable(name = "GIT_EXEC_PATH", value = "/evil")
                variable(name = "PATH", value = "/usr/bin")
            }
            val git = git(launcher) {
                environment = base
                authorization = TOKEN
                timeout = 3.seconds
            }

            git.open(ROOT)

            val command = launcher.commands.last()
            val variables = command.environment
            variables.variable("GIT_DIR") shouldBe null
            variables.variable("GIT_EXEC_PATH") shouldBe null
            variables.variable("PATH") shouldBe "/usr/bin"
            variables.variable("LC_ALL") shouldBe "C"
            variables.variable("GIT_TERMINAL_PROMPT") shouldBe "0"
            variables.variable("GIT_LITERAL_PATHSPECS") shouldBe "1"
            val count = variables.variable("GIT_CONFIG_COUNT").orEmpty()
            val settings = (0 until count.toInt()).associate { index ->
                variables.variable("GIT_CONFIG_KEY_$index") to variables.variable("GIT_CONFIG_VALUE_$index")
            }
            settings["protocol.ext.allow"] shouldBe "never"
            settings["core.fsmonitor"] shouldBe "false"
            settings["http.extraHeader"] shouldBe "Authorization: $TOKEN"
            command.arguments.joinToString(" ") shouldNotContain "secret"
            command.timeout shouldBe 3.seconds
            command.workingDirectory shouldBe ROOT
            git.toString() shouldNotContain "secret"
        }

        test("init and clone pass names, urls and directories after their options") {
            val launcher = scripted()
            val git = git(launcher)

            git.init("/new", isBare = true, initialBranch = RefName("main"))
            git.clone(url = RemoteUrl(URL), directory = "/clone") {
                branch = RefName("dev")
                depth = 1
            }

            val arguments = launcher.commands.map { command -> command.arguments }
            arguments shouldContainAll listOf(
                listOf("init", "--quiet", "--bare", "--initial-branch=main", "--", "/new"),
                listOf("clone", "--quiet", "--branch=dev", "--depth=1", "--no-single-branch", "--", URL, "/clone"),
            )
            launcher.commands.single { command -> command.arguments.first() == "clone" }.timeout shouldBe
                GitBuilder.DEFAULT_NETWORK_TIMEOUT
        }

        test("a bare repository is rooted at itself") {
            val launcher = scripted(bare = "true\n/srv/a.git\n")

            val opened = git(launcher).open(BARE)
            val repository = opened.getOrNull()

            repository?.root shouldBe BARE
            repository?.isBare shouldBe true
            requireNotNull(repository).toString() shouldBe """Repository("$BARE", isBare=true)"""
        }

        test("output that cannot be read fails as unreadable") {
            val launcher = scripted {
                on(GIT, STATUS, result = TestProcessResults.exited(output = "nonsense"))
                on(GIT, REV_PARSE, "--verify", result = TestProcessResults.exited(output = "not-an-id"))
            }
            val opened = git(launcher).open(ROOT)
            val repository = opened.getOrNull()

            repository?.status() shouldBe Outcome.Failure(GitFailure.Unreadable)
            repository?.resolve(Revision("HEAD")) shouldBe Outcome.Failure(GitFailure.Unreadable)
        }
    }

    context("arguments") {
        test("that break a limit throw before git starts") {
            val opened = git(scripted()).open(ROOT)
            val repository = requireNotNull(opened.getOrNull())
            val git = git(scripted())

            shouldThrow<IllegalArgumentException> { git.open("relative") }
            shouldThrow<IllegalArgumentException> { git.init("") }
            shouldThrow<ValidationException> { git.clone(RemoteUrl("/a"), "/b") { depth = 0 } }
            shouldThrow<IllegalArgumentException> { repository.add(emptyList()) }
            shouldThrow<IllegalArgumentException> { repository.add(listOf("a\u0000b")) }
            shouldThrow<IllegalArgumentException> { repository.remove(List(GitLimits.MAX_PATHS + 1) { "a" }) }
            shouldThrow<IllegalArgumentException> { repository.commit("") }
            shouldThrow<IllegalArgumentException> { repository.log(maxCount = 0) }
            shouldThrow<IllegalArgumentException> { repository.stashes.push("a\u0000") }
            shouldThrow<IllegalArgumentException> { repository.tags.create(RefName("v1"), message = "") }
            shouldThrow<IllegalArgumentException> { repository.config.set(ConfigKey("a.b"), "a\u0000") }
        }

        test("the configuration refuses what git could not run") {
            listOf<GitBuilder.() -> Unit>(
                { executable = "bin/git" },
                { executable = "" },
                { executable = "C:git" },
                { timeout = Duration.ZERO },
                { networkTimeout = Duration.INFINITE },
                { outputLimit = 0 },
                { authorization = "" },
                { authorization = "a\nb" },
            ).forEach { invalid -> shouldThrow<ValidationException> { git(ScriptedLauncher(), invalid) } }
            val configuration = git(ScriptedLauncher()) {
                executable = "/usr/bin/git"
                environment = Environment.EMPTY
                outputLimit = 1
            }.configuration
            configuration.executable shouldBe "/usr/bin/git"
            configuration.environment shouldBe Environment.EMPTY
            configuration.outputLimit shouldBe 1
            configuration.authorization shouldBe null
            configuration.toString() shouldBe "GitConfiguration(executable=\"/usr/bin/git\", timeout=1m, " +
                "networkTimeout=10m, authorization=none, hooks=Enabled, signing=User, " +
                "transports=[Https, Http, Ssh, Git, File], logging=GitLogging(logger=none), " +
                "metrics=GitMetrics(registry=none))"
            shouldThrow<IllegalStateException> {
                val builder = GitBuilder()
                builder.build()
                builder.executable = "late"
            }
        }
    }

    test("the groups of a repository name themselves") {
        val opened = git(scripted()).open(ROOT)
        val repository = requireNotNull(opened.getOrNull())

        val groups = listOf(
            repository.branches,
            repository.tags,
            repository.remotes,
            repository.config,
            repository.stashes,
        )
        val names = groups.map { group -> group.toString() }

        names shouldBe listOf("Branches", "Tags", "Remotes", "RepositoryConfig", "Stashes")
        repository.status().shouldBeInstanceOf<Outcome.Failure<GitFailure>>()
    }
})

private fun scripted(
    version: String = "git version 2.47.1",
    bare: String = "false\n/repo/.git\n",
    first: ScriptedLauncher.() -> Unit = {},
): ScriptedLauncher {
    val launcher = ScriptedLauncher(fallback = TestProcessResults.exited())
    launcher.first()
    launcher.on(GIT, VERSION, result = TestProcessResults.exited(output = version))
    launcher.on(GIT, REV_PARSE, "--is-bare-repository", result = TestProcessResults.exited(output = bare))
    launcher.on(GIT, REV_PARSE, "--show-toplevel", result = TestProcessResults.exited(output = "$ROOT\n"))
    val notRepository = TestProcessResults.exited(exitCode = FATAL, error = "fatal: not a git repository")
    launcher.on(GIT, STATUS, result = notRepository)
    return launcher
}

private infix fun <T> List<T>.shouldContainAll(expected: List<T>) {
    expected.forEach { item -> (item in this) shouldBe true }
}
