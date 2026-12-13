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

package com.davils.kommit.core.diff

import com.davils.knot.process.ProcessResult
import com.davils.knot.testing.TestProcessResults
import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.GitLimits
import com.davils.kommit.core.fixture.GIT
import com.davils.kommit.core.fixture.lines
import com.davils.kommit.core.fixture.repository
import com.davils.kommit.core.fixture.scripted
import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.ref.Revision
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.validation.report.ValidationException
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import kotlinx.io.bytestring.ByteString
import kotlin.time.Duration

private const val ID: String = "1111111111111111111111111111111111111111"
private const val FILE: String = "a.txt"
private const val SECRET: String = "secret"
private const val OPTIONS: String = "--raw -z --patch --no-color --no-ext-diff --no-textconv --no-abbrev --full-index"
private val INVALID: ByteString = ByteString(-1, -2)
private val MAIN: Revision = Revision("main")
private val NEXT: Revision = Revision("next")

class DiffTest : FunSpec({
    test("a patch and the changes of a commit build their command lines") {
        val launcher = scripted()
        val repository = launcher.repository()

        repository.patch()
        repository.patch {
            from = MAIN
            to = NEXT
            isStaged = true
            paths = listOf(FILE)
            contextLines = 0
            whitespace = Whitespace.IgnoreAll
            isDetectingRenames = false
        }
        repository.changes(MAIN)

        val lines = launcher.lines().filter { line -> line.startsWith("diff") }
        lines shouldBe listOf(
            "diff $OPTIONS -U3 --find-renames --end-of-options --",
            "diff $OPTIONS -U0 --no-renames --ignore-all-space --cached --end-of-options main next -- a.txt",
            "diff-tree --root -r --no-commit-id --find-renames -U3 $OPTIONS --end-of-options main --",
        )
    }

    test("options that break a limit are refused before git starts") {
        val repository = scripted().repository()
        val refused: List<DiffOptionsBuilder.() -> Unit> = listOf(
            { contextLines = -1 },
            { contextLines = GitLimits.MAX_CONTEXT_LINES + 1 },
            { paths = listOf("") },
            { to = NEXT },
        )

        refused.forEach { block -> shouldThrow<ValidationException> { repository.patch(block) } }
        shouldThrow<IllegalArgumentException> { repository.changes(MAIN, contextLines = -1) }
        DiffOptionsBuilder().toString() shouldBe "DiffOptionsBuilder"
        DiffOptions(DiffOptionsBuilder()).toString() shouldBe "DiffOptions(from=none, to=none, isStaged=false, " +
            "paths=0, contextLines=3, whitespace=Exact, isDetectingRenames=true)"
    }

    test("output that cannot be read fails as unreadable") {
        val launcher = scripted { on(GIT, "diff", result = TestProcessResults.exited(output = "nonsense")) }

        launcher.repository().patch() shouldBe Outcome.Failure(GitFailure.Unreadable)
    }

    test("contents read bytes and text and check for a path") {
        val bytes = TestProcessResults.exited(output = "hé")
        val invalid = ProcessResult.Exited(
            exitCode = 0,
            output = INVALID,
            error = ByteString(),
            elapsed = Duration.ZERO,
        )
        val reading = scripted { on(GIT, "cat-file", result = bytes) }
        val broken = scripted { on(GIT, "cat-file", result = invalid) }
        val existing = scripted { on(GIT, "rev-parse", "--verify", result = TestProcessResults.exited(output = ID)) }

        reading.repository().contents.readText(MAIN, FILE) shouldBe Outcome.Success("hé")
        broken.repository().contents.read(MAIN, FILE) shouldBe Outcome.Success(INVALID)
        broken.repository().contents.readText(MAIN, FILE) shouldBe Outcome.Failure(GitFailure.Unreadable)
        existing.repository().contents.exists(MAIN, FILE) shouldBe Outcome.Success(true)
        val missing = scripted().repository()
        missing.contents.exists(MAIN, FILE) shouldBe Outcome.Success(false)
        reading.lines().last() shouldBe "cat-file blob --end-of-options main:a.txt"
        shouldThrow<IllegalArgumentException> { reading.repository().contents.read(MAIN, "") }
        reading.repository().contents.toString() shouldBe "Contents"
    }

    test("the values of a patch compare and never show the content of a file") {
        val line = DiffLine(DiffLineKind.Added, SECRET, hasNewline = true)
        val hunk = Hunk(oldStart = 1, oldCount = 0, newStart = 1, newCount = 1, section = SECRET, lines = listOf(line))
        val file = filePatch(FILE, listOf(hunk))
        val pairs: List<Pair<Any, Any>> = listOf(
            line to DiffLine(DiffLineKind.Removed, SECRET, hasNewline = true),
            hunk to Hunk(oldStart = 1, oldCount = 0, newStart = 1, newCount = 1, section = "", lines = emptyList()),
            file to filePatch("b.txt", emptyList()),
            Patch(listOf(file)) to Patch(emptyList()),
        )

        pairs.forEach { [value, other] ->
            value shouldBe value
            value.hashCode() shouldBe value.hashCode()
            (value == other) shouldBe false
            value.toString() shouldNotContain SECRET
        }
        line.toString() shouldBe "DiffLine(Added, length=6, hasNewline=true)"
        hunk.toString() shouldBe "Hunk(-1,0 +1,1, lines=1)"
        Patch(listOf(file)).toString() shouldBe "Patch(files=1)"
        HostileFragments.all.forEach { fragment ->
            isSafeToShow(filePatch(fragment, emptyList()).toString()) shouldBe true
        }
    }
})

private fun filePatch(path: String, hunks: List<Hunk>): FilePatch = FilePatch(
    path = path,
    previousPath = path,
    kind = ChangeKind.Renamed,
    similarity = 90,
    oldMode = FileMode.Regular,
    newMode = FileMode.Regular,
    oldId = ObjectId(ID),
    newId = null,
    isBinary = false,
    hunks = hunks,
)
