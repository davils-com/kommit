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

package com.davils.kommit.core.stash

import com.davils.knot.testing.TestProcessResults
import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.GitLimits
import com.davils.kommit.core.fixture.GIT
import com.davils.kommit.core.fixture.lines
import com.davils.kommit.core.fixture.repository
import com.davils.kommit.core.fixture.scripted
import com.davils.kommit.core.internal.parseStashCommit
import com.davils.kommit.core.internal.parseStashes
import com.davils.kommit.core.ref.ObjectId
import com.davils.kore.core.outcome.Outcome
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.io.bytestring.decodeToString

private const val OLD: String = "1111111111111111111111111111111111111111"
private const val SAVED: String = "2222222222222222222222222222222222222222"
private const val RENAMED: String = "3333333333333333333333333333333333333333"
private const val TREE: String = "4444444444444444444444444444444444444444"
private const val MESSAGE: String = "secret plan"
private const val U: Char = '\u001f'
private const val Z: Char = '\u0000'
private const val N: Char = '\n'
private const val LOG: String = "log"
private const val COMMIT_TREE: String = "commit-tree"
private const val SECOND: Int = 1
private const val THIRD: Int = 2
private const val FOURTH: Int = 3
private const val FIFTH: Int = 4
private const val ESCAPE: String = "a\u001b[31m"
private const val REV_PARSE: String = "rev-parse"
private const val VERIFY: String = "--verify"
private const val STASH: String = "stash"
private const val IDENTITY: String = "Ada${U}ada@example.com${U}1 +0000"

private val SAVED_STASH = TestProcessResults.exited(output = "$SAVED$N")

class StashesTest : FunSpec({
    test("a message reaches git through the standard input only") {
        val launcher = scripted {
            on(GIT, REV_PARSE, VERIFY, result = SAVED_STASH)
            on(GIT, LOG, result = TestProcessResults.exited(output = "$TREE$U$OLD $SAVED$U$IDENTITY$U$IDENTITY\n"))
            on(GIT, COMMIT_TREE, result = TestProcessResults.exited(output = "$RENAMED\n"))
        }
        val stashes = launcher.repository().stashes

        stashes.push(MESSAGE, isIncludingUntracked = true, isKeepingIndex = true)

        launcher.lines().none { line -> MESSAGE in line } shouldBe true
        val tree = launcher.commands.single { command -> command.arguments.first() == COMMIT_TREE }
        tree.input?.decodeToString() shouldBe MESSAGE
        tree.arguments shouldBe listOf("commit-tree", TREE, "-p", OLD, "-p", SAVED, "-F", "-")
        tree.environment.variable("GIT_AUTHOR_NAME") shouldBe "Ada"
        tree.environment.variable("GIT_COMMITTER_DATE") shouldBe "1 +0000"
        launcher.lines().filter { line -> line.startsWith(STASH) } shouldBe listOf(
            "stash push --include-untracked --keep-index",
            "stash store --quiet $RENAMED",
            "stash drop --quiet --end-of-options stash@{1}",
        )
    }

    test("a push without changes saves nothing and renames nothing") {
        val launcher = scripted {
            on(GIT, STASH, "push", result = TestProcessResults.exited(output = "No local changes to save\n"))
        }

        val pushed = launcher.repository().stashes.push(MESSAGE)

        pushed shouldBe Outcome.Success(null)
        launcher.lines().none { line -> line.startsWith(COMMIT_TREE) } shouldBe true
    }

    test("a push without a message keeps the entry of git") {
        val launcher = scripted {
            on(GIT, REV_PARSE, VERIFY, result = SAVED_STASH)
        }

        launcher.repository().stashes.push() shouldBe Outcome.Success(ObjectId(SAVED))
    }

    test("a commit that cannot be read or written fails as unreadable") {
        val unreadable = scripted {
            on(GIT, REV_PARSE, VERIFY, result = SAVED_STASH)
            on(GIT, LOG, result = TestProcessResults.exited(output = "nonsense"))
        }
        val unwritten = scripted {
            on(GIT, REV_PARSE, VERIFY, result = SAVED_STASH)
            on(GIT, LOG, result = TestProcessResults.exited(output = "$TREE$U$OLD $SAVED$U$IDENTITY$U$IDENTITY"))
            on(GIT, COMMIT_TREE, result = TestProcessResults.exited(output = "nonsense"))
        }
        listOf(unreadable, unwritten).forEach { launcher ->
            launcher.repository().stashes.push(MESSAGE) shouldBe Outcome.Failure(GitFailure.Unreadable)
        }
    }

    test("lists, applies, pops, drops and clears entries") {
        val launcher = scripted {
            on(GIT, STASH, "list", result = TestProcessResults.exited(output = "$SAVED${U}one$N$Z$N$OLD${U}two$N$Z"))
        }
        val stashes = launcher.repository().stashes

        val entries = stashes.list()
        stashes.apply(StashIndex(SECOND), isRestoringIndex = true)
        stashes.pop()
        stashes.drop(StashIndex(THIRD))
        stashes.clear()

        entries shouldBe Outcome.Success(
            listOf(
                StashEntry(StashIndex.NEWEST, ObjectId(SAVED), "one"),
                StashEntry(StashIndex(SECOND), ObjectId(OLD), "two"),
            ),
        )
        val stashing = launcher.lines().filter { line -> line.startsWith(STASH) }
        stashing.drop(1) shouldBe listOf(
            "stash apply --quiet --index --end-of-options stash@{1}",
            "stash pop --quiet --end-of-options stash@{0}",
            "stash drop --quiet --end-of-options stash@{2}",
            "stash clear",
        )
        stashes.toString() shouldBe "Stashes"
    }

    test("readers refuse what they cannot read") {
        parseStashes("nonsense${U}x$Z") shouldBe null
        parseStashes("$SAVED$Z") shouldBe null
        parseStashes("") shouldBe emptyList()
        parseStashCommit("$TREE$U$OLD$U$IDENTITY$U$IDENTITY") shouldBe null
        parseStashCommit("$TREE$U$OLD x$U$IDENTITY$U$IDENTITY") shouldBe null
        parseStashCommit("nonsense$U$OLD $SAVED$U$IDENTITY$U$IDENTITY") shouldBe null
        parseStashCommit("$TREE$U$OLD $SAVED") shouldBe null
    }

    test("an index and an entry show what they hold, escaped") {
        val entry = StashEntry(StashIndex(FOURTH), ObjectId(SAVED), ESCAPE)
        val same = StashEntry(StashIndex(FOURTH), ObjectId(SAVED), ESCAPE)

        StashIndex(FOURTH).toString() shouldBe "stash@{3}"
        entry.toString() shouldBe """StashEntry(stash@{3}, id=$SAVED, message="a\u{001B}[31m")"""
        entry shouldBe same
        entry.hashCode() shouldBe same.hashCode()
        (entry == StashEntry(StashIndex(FIFTH), ObjectId(SAVED), ESCAPE)) shouldBe false
        shouldThrow<IllegalArgumentException> { StashIndex(-1) }
        shouldThrow<IllegalArgumentException> { StashIndex(GitLimits.MAX_STASH_INDEX + 1) }
    }
})
