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

package com.davils.kommit.core.worktree

import com.davils.knot.testing.TestProcessResults
import com.davils.kommit.core.fixture.GIT
import com.davils.kommit.core.fixture.lines
import com.davils.kommit.core.fixture.repository
import com.davils.kommit.core.fixture.scripted
import com.davils.kommit.core.internal.parseWorktrees
import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.ref.Revision
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

private const val ID: String = "1111111111111111111111111111111111111111"
private const val ZERO: String = "0000000000000000000000000000000000000000"
private const val MAIN_PATH: String = "/repo"
private const val LINKED: String = "/wt two"
private const val BARE: String = "/bare.git"
private const val Z: Char = '\u0000'
private val FEATURE: RefName = RefName("feature")

private fun worktree(
    path: String,
    head: ObjectId? = null,
    branch: RefName? = null,
    isBare: Boolean = false,
    isLocked: Boolean = false,
    isPrunable: Boolean = false,
): Worktree = Worktree(
    path = path,
    head = head,
    branch = branch,
    isBare = isBare,
    isLocked = isLocked,
    isPrunable = isPrunable,
)

class WorktreesTest : FunSpec({
    test("the porcelain list of worktrees is read") {
        val output = "worktree $MAIN_PATH${Z}HEAD $ID${Z}branch refs/heads/main$Z$Z" +
            "worktree $LINKED${Z}HEAD $ID${Z}detached${Z}locked on usb${Z}prunable gitdir gone$Z$Z" +
            "worktree $BARE${Z}bare$Z$Z" +
            "worktree /new${Z}HEAD $ZERO${Z}branch refs/heads/feature${Z}future field$Z$Z"

        parseWorktrees(output) shouldBe listOf(
            worktree(path = MAIN_PATH, head = ObjectId(ID), branch = RefName("main")),
            worktree(path = LINKED, head = ObjectId(ID), isLocked = true, isPrunable = true),
            worktree(path = BARE, isBare = true),
            worktree(path = "/new", branch = FEATURE),
        )
    }

    test("records that cannot be read are refused") {
        listOf(
            "HEAD $ID$Z$Z",
            "worktree $Z$Z",
            "worktree /a${Z}HEAD nonsense$Z$Z",
            "worktree /a${Z}branch refs/tags/v1$Z$Z",
            "worktree /a${Z}branch refs/heads/-x$Z$Z",
        ).forEach { output -> parseWorktrees(output) shouldBe null }
    }

    test("list, add, remove and prune build their command lines") {
        val listed = "worktree $MAIN_PATH${Z}bare$Z$Z"
        val launcher = scripted { on(GIT, "worktree", "list", result = TestProcessResults.exited(output = listed)) }
        val worktrees = launcher.repository().worktrees

        worktrees.list() shouldBe Outcome.Success(listOf(worktree(path = MAIN_PATH, isBare = true)))
        worktrees.add(LINKED)
        worktrees.add(LINKED, start = Revision("v1"))
        worktrees.add(LINKED, branch = FEATURE)
        worktrees.add(path = LINKED, branch = FEATURE, isCreatingBranch = true, start = Revision("main"))
        worktrees.remove(LINKED)
        worktrees.remove(LINKED, isForced = true)
        worktrees.prune()

        launcher.lines() shouldContainAll listOf(
            "worktree list --porcelain -z",
            "worktree add --quiet --detach -- $LINKED",
            "worktree add --quiet --detach -- $LINKED v1",
            "worktree add --quiet -- $LINKED feature",
            "worktree add --quiet -bfeature -- $LINKED main",
            "worktree remove -- $LINKED",
            "worktree remove --force -- $LINKED",
            "worktree prune",
        )
    }

    test("arguments that break a limit throw before git starts") {
        val worktrees = scripted().repository().worktrees

        shouldThrow<IllegalArgumentException> { worktrees.add("relative") }
        shouldThrow<IllegalArgumentException> { worktrees.add(LINKED, isCreatingBranch = true) }
        shouldThrow<IllegalArgumentException> { worktrees.add(LINKED, branch = FEATURE, start = Revision("v1")) }
        shouldThrow<IllegalArgumentException> { worktrees.remove("/a\u0000b") }
        worktrees.toString() shouldBe "Worktrees"
    }

    test("a worktree shows its path escaped") {
        HostileFragments.all.forEach { fragment -> isSafeToShow(worktree(path = fragment).toString()) shouldBe true }
        val linked = worktree(path = LINKED, head = ObjectId(ID), branch = FEATURE)
        linked.toString() shouldBe "Worktree(\"$LINKED\", head=$ID, branch=feature, isBare=false, isLocked=false, " +
            "isPrunable=false)"
        worktree(path = BARE).toString() shouldBe
            "Worktree(\"$BARE\", head=none, branch=none, isBare=false, isLocked=false, isPrunable=false)"
        linked.hashCode() shouldBe worktree(path = LINKED, head = ObjectId(ID), branch = FEATURE).hashCode()
        linked shouldNotBe worktree(path = LINKED)
    }
})
