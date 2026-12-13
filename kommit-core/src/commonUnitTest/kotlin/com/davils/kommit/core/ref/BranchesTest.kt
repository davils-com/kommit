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
import com.davils.kommit.core.fixture.GIT
import com.davils.kommit.core.fixture.lines
import com.davils.kommit.core.fixture.repository
import com.davils.kommit.core.fixture.scripted
import com.davils.kore.core.outcome.Outcome
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val ID: String = "1111111111111111111111111111111111111111"
private const val Z: Char = '\u0000'
private const val SYMBOLIC_REF: String = "symbolic-ref"
private const val FOR_EACH_REF: String = "for-each-ref"
private const val BRANCH: String = "branch"
private val MAIN: RefName = RefName("main")
private val ORIGIN: RemoteName = RemoteName("origin")

class BranchesTest : FunSpec({
    test("reads remote-tracking branches without the symbolic head of a remote") {
        val output = "refs/remotes/origin/HEAD$Z$ID${Z}refs/remotes/origin/main\n" +
            "refs/remotes/origin/feature/x$Z$ID$Z\n"
        val launcher = scripted { on(GIT, FOR_EACH_REF, result = TestProcessResults.exited(output = output)) }

        val branches = launcher.repository().branches.remoteTracking()

        branches shouldBe Outcome.Success(listOf(RemoteBranch(ORIGIN, RefName("feature/x"), ObjectId(ID))))
        RemoteBranch(ORIGIN, MAIN, ObjectId(ID)).toString() shouldBe "RemoteBranch(origin/main, head=$ID)"
    }

    test("refuses remote-tracking branches it cannot read") {
        val refused = listOf("refs/remotes/origin$Z$ID$Z\n", "refs/remotes/origin/main${Z}bad$Z\n", "x\n")
        refused.forEach { output ->
            val launcher = scripted { on(GIT, FOR_EACH_REF, result = TestProcessResults.exited(output = output)) }
            launcher.repository().branches.remoteTracking() shouldBe Outcome.Failure(GitFailure.Unreadable)
        }
    }

    test("reads the current branch, none for a detached head, and refuses anything else") {
        val current = scripted {
            on(GIT, SYMBOLIC_REF, result = TestProcessResults.exited(output = "refs/heads/main\n"))
        }
        val detached = scripted { on(GIT, SYMBOLIC_REF, result = TestProcessResults.exited(exitCode = 1)) }
        val strange = scripted {
            on(GIT, SYMBOLIC_REF, result = TestProcessResults.exited(output = "refs/tags/v1\n"))
        }

        current.repository().branches.current() shouldBe Outcome.Success(MAIN)
        detached.repository().branches.current() shouldBe Outcome.Success(null)
        strange.repository().branches.current() shouldBe Outcome.Failure(GitFailure.Unreadable)
    }

    test("rename and upstreams pass names after the end of the options") {
        val launcher = scripted()
        val branches = launcher.repository().branches

        branches.rename(from = MAIN, to = RefName("trunk"))
        branches.setUpstream(MAIN, ORIGIN, RefName("trunk"))
        branches.unsetUpstream(MAIN)

        launcher.lines().filter { line -> line.startsWith(BRANCH) } shouldBe listOf(
            "branch --move --end-of-options main trunk",
            "branch --set-upstream-to=origin/trunk --end-of-options main",
            "branch --unset-upstream --end-of-options main",
        )
    }
})
