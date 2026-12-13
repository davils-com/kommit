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

package com.davils.kommit.core.merge

import com.davils.knot.process.ProcessResult
import com.davils.knot.testing.TestProcessResults
import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.GitLimits
import com.davils.kommit.core.fixture.GIT
import com.davils.kommit.core.fixture.SequencedLauncher
import com.davils.kommit.core.fixture.lines
import com.davils.kommit.core.fixture.repository
import com.davils.kommit.core.fixture.scripted
import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.ref.Revision
import com.davils.kore.core.outcome.Outcome
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.io.bytestring.decodeToString

private const val BEFORE: String = "1111111111111111111111111111111111111111"
private const val AFTER: String = "2222222222222222222222222222222222222222"
private const val AMENDED: String = "3333333333333333333333333333333333333333"
private const val Z: Char = '\u0000'
private const val N: Char = '\n'
private const val REV_PARSE: String = "rev-parse"
private const val VERIFY: String = "--verify"
private const val END: String = "--end-of-options"
private const val MERGE: String = "merge"
private const val CONFLICTED_PATH: String = "a.txt"
private const val MESSAGE: String = "Merge the feature"
private const val STATUS: String = "# branch.oid $BEFORE$Z# branch.head main${Z}u UU N... " +
    "100644 100644 100644 100644 $BEFORE $AFTER $AMENDED $CONFLICTED_PATH$Z"
private val FEATURE: Revision = Revision("feature")

class MergeTest : FunSpec({
    test("a merge builds its command line for every mode") {
        val launcher = scripted()
        val repository = launcher.repository()

        MergeMode.entries.forEach { mode -> repository.merge(FEATURE, mode) }

        launcher.lines().filter { line -> line.startsWith(MERGE) } shouldBe listOf(
            "merge --ff --no-edit --end-of-options feature",
            "merge --ff-only --no-edit --end-of-options feature",
            "merge --no-ff --no-edit --end-of-options feature",
        )
    }

    test("a merge tells a fast-forward from a merge commit and from nothing") {
        val forwarded = moving(TestProcessResults.exited(output = "Updating 1..2${N}Fast-forward$N"))
        val merged = moving(TestProcessResults.exited(output = "Merge made by the 'ort' strategy.$N"))
        val unchanged = SequencedLauncher()

        forwarded.repository().merge(FEATURE) shouldBe Outcome.Success(MergeResult.FastForwarded(ObjectId(AFTER)))
        merged.repository().merge(FEATURE) shouldBe Outcome.Success(MergeResult.Merged(ObjectId(AFTER)))
        unchanged.repository().merge(FEATURE) shouldBe Outcome.Success(MergeResult.UpToDate)
    }

    test("the message of a merge commit reaches git through the standard input") {
        val launcher = moving(TestProcessResults.exited())
        launcher.queue(REV_PARSE, VERIFY, END, results = listOf(TestProcessResults.exited(output = AMENDED)))

        val merged = launcher.repository().merge(FEATURE, MergeMode.NoFastForward, MESSAGE)

        merged shouldBe Outcome.Success(MergeResult.Merged(ObjectId(AMENDED)))
        val amend = launcher.commands.single { command -> "--amend" in command.arguments }
        amend.input?.decodeToString() shouldBe MESSAGE
        launcher.lines().none { line -> MESSAGE in line } shouldBe true
    }

    test("a merge that stops at conflicts reports their paths") {
        val stopped = TestProcessResults.exited(exitCode = 1, output = "CONFLICT (content): Merge conflict in a.txt")
        val launcher = scripted {
            on(GIT, MERGE, result = stopped)
            on(GIT, "status", result = TestProcessResults.exited(output = STATUS))
        }

        val merged = launcher.repository().merge(FEATURE)

        merged shouldBe Outcome.Success(MergeResult.Conflicted(listOf(CONFLICTED_PATH)))
    }

    test("a merge that git refuses fails as git says") {
        val refused = TestProcessResults.exited(exitCode = 1, error = "merge: nope - not something we can merge")
        val launcher = scripted { on(GIT, MERGE, result = refused) }

        val merged = launcher.repository().merge(FEATURE)

        merged shouldBe Outcome.Failure(GitFailure.UnknownRevision("merge: nope - not something we can merge"))
    }

    test("rebase, cherry-pick and revert pass revisions after the end of the options") {
        val launcher = scripted()
        val repository = launcher.repository()
        val commits = listOf(Revision("a1"), Revision("b2"))

        repository.rebase(Revision("main"), onto = Revision("next"))
        repository.cherryPick(commits)
        repository.revert(commits)

        val lines = launcher.lines().filterNot { line -> line.startsWith(REV_PARSE) }
        lines.takeLast(LAST_THREE) shouldBe listOf(
            "rebase --onto=next --end-of-options main",
            "cherry-pick --end-of-options a1 b2",
            "revert --no-edit --end-of-options a1 b2",
        )
        shouldThrow<IllegalArgumentException> { repository.cherryPick(emptyList()) }
        val tooMany = List(GitLimits.MAX_COMMITS_PER_OPERATION + 1) { FEATURE }
        shouldThrow<IllegalArgumentException> { repository.revert(tooMany) }
        shouldThrow<IllegalArgumentException> { repository.merge(FEATURE, message = "") }
    }

    test("results compare and show what they hold") {
        val conflicted = MergeResult.Conflicted(listOf(CONFLICTED_PATH, "secret.txt"))

        conflicted.toString() shouldBe "Conflicted(paths=2)"
        conflicted.hashCode() shouldBe listOf(CONFLICTED_PATH, "secret.txt").hashCode()
        (conflicted == MergeResult.Conflicted(emptyList())) shouldBe false
        MergeResult.Merged(ObjectId(AFTER)).toString() shouldBe "Merged($AFTER)"
        MergeResult.Merged(ObjectId(AFTER)).hashCode() shouldBe ObjectId(AFTER).hashCode()
        (MergeResult.Merged(ObjectId(AFTER)) == MergeResult.Merged(ObjectId(BEFORE))) shouldBe false
        MergeResult.FastForwarded(ObjectId(AFTER)).toString() shouldBe "FastForwarded($AFTER)"
        MergeResult.FastForwarded(ObjectId(AFTER)).hashCode() shouldBe ObjectId(AFTER).hashCode()
        (MergeResult.FastForwarded(ObjectId(AFTER)) == MergeResult.UpToDate) shouldBe false
    }
})

private const val LAST_THREE: Int = 3

private fun moving(merged: ProcessResult): SequencedLauncher {
    val launcher = SequencedLauncher()
    val heads = listOf(TestProcessResults.exited(output = "$BEFORE$N"), TestProcessResults.exited(output = "$AFTER$N"))
    launcher.queue(REV_PARSE, VERIFY, results = heads)
    launcher.queue(MERGE, results = listOf(merged))
    return launcher
}
