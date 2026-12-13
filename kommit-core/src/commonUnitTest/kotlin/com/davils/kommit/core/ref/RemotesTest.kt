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

package com.davils.kommit.core.ref

import com.davils.knot.testing.TestProcessResults
import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.PullStrategy
import com.davils.kommit.core.fixture.GIT
import com.davils.kommit.core.fixture.MAIN
import com.davils.kommit.core.fixture.lines
import com.davils.kommit.core.fixture.repository
import com.davils.kommit.core.fixture.scripted
import com.davils.kore.core.outcome.Outcome
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

private const val COMMANDS: Int = 3
private const val TAB: Char = '\t'
private const val REJECTED: String = "!${TAB}refs/heads/main:refs/heads/main$TAB[rejected]"
private val ORIGIN: RemoteName = RemoteName("origin")
private const val ID: String = "1111111111111111111111111111111111111111"
private const val LS_REMOTE: String = "ls-remote"

class RemotesTest : FunSpec({
    test("names reach git after the end of its options") {
        val launcher = scripted()
        val remotes = launcher.repository().remotes

        remotes.fetch(ORIGIN, isPruning = true)
        remotes.pull(ORIGIN, MAIN, PullStrategy.Rebase)
        remotes.push(ORIGIN, MAIN)

        val lines = launcher.lines().filterNot { line -> line.startsWith("rev-parse") }
        lines.takeLast(COMMANDS) shouldBe listOf(
            "fetch --quiet --prune --end-of-options origin",
            "pull --quiet --rebase --end-of-options origin main",
            "push --porcelain --end-of-options origin main",
        )
    }

    test("a push that fails without a rejected ref is told apart by what git says") {
        val denied = TestProcessResults.exited(exitCode = 1, error = "fatal: Authentication failed for 'x'")
        val rejected = TestProcessResults.exited(exitCode = 1, output = REJECTED)
        val failing = scripted { on(GIT, "push", result = denied) }.repository()
        val refusing = scripted { on(GIT, "push", result = rejected) }.repository()

        val failed = failing.remotes.push(ORIGIN).shouldBeInstanceOf<Outcome.Failure<GitFailure>>()
        val refused = refusing.remotes.push(ORIGIN)

        failed.failure.shouldBeInstanceOf<GitFailure.AuthenticationFailed>()
        refused shouldBe Outcome.Failure(GitFailure.Rejected(listOf("refs/heads/main")))
    }

    test("fetch, push and the remote operations build their command lines") {
        val launcher = scripted()
        val remotes = launcher.repository().remotes

        remotes.fetch(ORIGIN, tags = TagFetch.All, depth = 1)
        remotes.fetch(tags = TagFetch.None)
        remotes.push(ORIGIN, tags = TagPush.Annotated)
        remotes.push(ORIGIN, tags = TagPush.All)
        remotes.pushTag(ORIGIN, RefName("v1"))
        remotes.deleteRemoteBranch(ORIGIN, MAIN)
        remotes.setUrl(ORIGIN, RemoteUrl("https://example.com/a.git"))
        remotes.rename(from = ORIGIN, to = RemoteName("upstream"))

        val lines = launcher.lines().filterNot { line -> line.startsWith("rev-parse") || line.startsWith("version") }
        lines shouldBe listOf(
            "fetch --quiet --tags --depth=1 --end-of-options origin",
            "fetch --quiet --no-tags --end-of-options",
            "push --porcelain --follow-tags --end-of-options origin",
            "push --porcelain --tags --end-of-options origin",
            "push --porcelain --end-of-options origin refs/tags/v1",
            "push --porcelain --delete --end-of-options origin main",
            "remote set-url --end-of-options origin https://example.com/a.git",
            "remote rename --end-of-options origin upstream",
        )
        shouldThrow<IllegalArgumentException> { remotes.fetch(depth = 0) }
    }

    test("reads the references of a remote and refuses what it cannot read") {
        val output = "$ID${TAB}HEAD\n$ID${TAB}refs/heads/main\n"
        val listing = scripted { on(GIT, LS_REMOTE, result = TestProcessResults.exited(output = output)) }
        val strange = scripted { on(GIT, LS_REMOTE, result = TestProcessResults.exited(output = "nonsense\n")) }

        val refs = listing.repository().remotes.listRemote(ORIGIN)

        val expected = listOf(RemoteRef("HEAD", ObjectId(ID)), RemoteRef("refs/heads/main", ObjectId(ID)))
        refs shouldBe Outcome.Success(expected)
        listing.lines().last() shouldBe "ls-remote --end-of-options origin"
        strange.repository().remotes.listRemote(ORIGIN) shouldBe Outcome.Failure(GitFailure.Unreadable)
        RemoteRef("HEAD", ObjectId(ID)).toString() shouldBe "RemoteRef(\"HEAD\", id=$ID)"
    }
})
