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

import com.davils.knot.process.StartFailure
import com.davils.knot.testing.ScriptedLauncher
import com.davils.knot.testing.TestProcessResults
import com.davils.kommit.core.fixture.ADA
import com.davils.kommit.core.fixture.ADA_EMAIL
import com.davils.kommit.core.fixture.CURRENT_VERSION
import com.davils.kommit.core.fixture.MAIN
import com.davils.kommit.core.history.Signature
import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.ref.RemoteName
import com.davils.kommit.core.ref.RemoteUrl
import com.davils.kommit.core.ref.Revision
import com.davils.kore.core.outcome.getOrNull
import com.davils.kore.core.validation.report.ValidationException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

private const val REV_PARSE: String = "rev-parse"
private const val GIT: String = "git"
private const val ROOT: String = "/repo"
private const val TOO_DEEP: Int = GitLimits.MAX_DEPTH + 1
private const val TOO_MANY: Int = GitLimits.MAX_LOG_COUNT + 1

class EdgesTest : FunSpec({
    test("every operation builds its command line") {
        val launcher = launcher()
        val git = git(launcher)
        val repository = requireNotNull(git.open(ROOT).getOrNull())

        git.init("/plain")
        repository.log(revision = Revision("v1..HEAD"), maxCount = 5, paths = listOf("src"))
        repository.branches.create(name = MAIN, start = Revision("HEAD~1"))
        repository.remotes.fetch()
        repository.remotes.pull(strategy = PullStrategy.Merge)
        repository.remotes.pull(remote = RemoteName("origin"))

        val lines = launcher.commands.map { command -> command.arguments.joinToString(" ") }
        lines.contains("init --quiet -- /plain") shouldBe true
        lines.any { line -> line.endsWith("--end-of-options v1..HEAD -- src") } shouldBe true
        lines.contains("branch --end-of-options main HEAD~1") shouldBe true
        lines.contains("fetch --quiet --end-of-options") shouldBe true
        lines.contains("pull --quiet --no-rebase --end-of-options") shouldBe true
        lines.contains("pull --quiet --ff-only --end-of-options origin") shouldBe true
    }

    test("arguments beyond the limits throw") {
        val git = git(launcher())
        val repository = requireNotNull(git.open(ROOT).getOrNull())
        val longValue = "x".repeat(GitLimits.MAX_CONFIG_VALUE_LENGTH + 1)

        shouldThrow<ValidationException> { git.clone(url = RemoteUrl("/a"), directory = "/b") { depth = TOO_DEEP } }
        shouldThrow<IllegalArgumentException> { repository.log(maxCount = TOO_MANY) }
        shouldThrow<IllegalArgumentException> { repository.config.set(ConfigKey("a.b"), longValue) }
        shouldThrow<ValidationException> { git(launcher()) { outputLimit = Int.MAX_VALUE } }
    }

    test("values tell themselves apart") {
        val notFound = GitFailure.NotStarted(StartFailure.NotFound)
        val unsupported = GitFailure.UnsupportedVersion(CURRENT_VERSION)

        notFound shouldNotBe GitFailure.NotStarted(StartFailure.Failed)
        unsupported.hashCode() shouldBe GitFailure.UnsupportedVersion(CURRENT_VERSION).hashCode()
        unsupported.toString() shouldBe "UnsupportedVersion(2.47.1)"
        Signature(name = ADA, email = ADA_EMAIL) shouldNotBe Signature(name = "Bob", email = ADA_EMAIL)
        ObjectId.isValid("-".repeat(ObjectId.SHA1_LENGTH)) shouldBe false
        Revision("HEAD").toString() shouldBe "HEAD"
        GitBuilder.DEFAULT_TIMEOUT shouldBe git(launcher()).configuration.timeout
        RefName.parseOrNull("feature") shouldBe RefName("feature")
    }
})

private fun launcher(): ScriptedLauncher {
    val launcher = ScriptedLauncher(fallback = TestProcessResults.exited())
    launcher.on(GIT, "version", result = TestProcessResults.exited(output = "git version $CURRENT_VERSION"))
    launcher.on(GIT, REV_PARSE, "--is-bare-repository", result = TestProcessResults.exited(output = "false\n/r\n"))
    launcher.on(GIT, REV_PARSE, "--show-toplevel", result = TestProcessResults.exited(output = "$ROOT\n"))
    launcher.on(GIT, REV_PARSE, "--verify", "--quiet", result = TestProcessResults.exited(exitCode = 1))
    return launcher
}
