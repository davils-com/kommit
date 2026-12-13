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

package com.davils.kommit.core.history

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
import kotlin.time.Instant

private const val ID: String = "1111111111111111111111111111111111111111"
private const val OTHER: String = "2222222222222222222222222222222222222222"
private const val MERGE_BASE: String = "merge-base"
private const val BLAME: String = "blame"
private const val FILE: String = "a.txt"
private const val AUTHOR: String = "Ada"
private const val SECONDS: Long = 1_700_000_000
private const val SKIP: Int = 4
private const val SINGLE: String = "$ID 1 1 1"
private const val THIRD: Int = 3
private const val TAB: Char = '\t'
private val MAIN: Revision = Revision("main")
private val FEATURE: Revision = Revision("feature")
private val PORCELAIN: String = listOf(
    "$ID 1 1 2",
    "author $AUTHOR",
    "author-mail <ada@example.com>",
    "author-time $SECONDS",
    "summary one",
    "boundary",
    "filename \"a b.txt\"",
    "\tfirst",
    "$ID 2 2",
    "\tsecond",
    "$OTHER 1 3 1",
    "author Bob",
    "author-mail <bob@example.com>",
    "author-time $SECONDS",
    "filename $FILE",
    "\t",
).joinToString(separator = "\n", postfix = "\n")

class HistoryTest : FunSpec({
    test("a log query builds its command line") {
        val launcher = scripted()
        val history = launcher.repository().history

        history.log {
            range(from = MAIN, to = FEATURE)
            maxCount = 2
            skip = SKIP
            since = Instant.fromEpochSeconds(1)
            until = Instant.fromEpochSeconds(2)
            author = "a.b*"
            isFirstParent = true
            isExcludingMerges = true
            paths = listOf(FILE)
            isFollowingRenames = true
        }
        history.log {}

        launcher.lines().filter { line -> line.startsWith("log") } shouldBe listOf(
            "log -z --format=%H%x1f%P%x1f%an%x1f%ae%x1f%at%x1f%cn%x1f%ce%x1f%ct%x1f%B --max-count=2 --skip=$SKIP " +
                "--since=@1 --until=@2 --author=a.b* --fixed-strings --first-parent --no-merges --follow " +
                "--end-of-options feature ^main -- a.txt",
            "log -z --format=%H%x1f%P%x1f%an%x1f%ae%x1f%at%x1f%cn%x1f%ce%x1f%ct%x1f%B --max-count=100 --skip=0 " +
                "--end-of-options --",
        )
    }

    test("a log query that breaks a limit is refused before git starts") {
        val history = scripted().repository().history
        val refused: List<LogQueryBuilder.() -> Unit> = listOf(
            { maxCount = 0 },
            { maxCount = GitLimits.MAX_LOG_COUNT + 1 },
            { skip = -1 },
            { author = "" },
            { author = "a\nb" },
            { paths = listOf("") },
            { isFollowingRenames = true },
            {
                since = Instant.fromEpochSeconds(2)
                until = Instant.fromEpochSeconds(1)
            },
        )

        refused.forEach { block -> shouldThrow<ValidationException> { history.log(block) } }
    }

    test("a log query shows its text escaped") {
        HostileFragments.all.forEach { fragment ->
            val builder = LogQueryBuilder()
            builder.author = fragment
            isSafeToShow(LogQuery(builder).toString()) shouldBe true
        }
        LogQueryBuilder().toString() shouldBe "LogQueryBuilder"
    }

    test("merge bases, ancestry, counts and descriptions read what git says") {
        val found = scripted { on(GIT, MERGE_BASE, result = TestProcessResults.exited(output = "$ID\n")) }
        val none = scripted { on(GIT, MERGE_BASE, result = TestProcessResults.exited(exitCode = 1)) }
        val strange = scripted { on(GIT, MERGE_BASE, result = TestProcessResults.exited(output = "x\n")) }
        val counted = scripted {
            on(GIT, "rev-list", result = TestProcessResults.exited(output = "2\t3\n"))
            on(GIT, "describe", result = TestProcessResults.exited(output = "v1-2-gabc\n"))
        }

        found.repository().history.mergeBase(first = MAIN, second = FEATURE) shouldBe Outcome.Success(ObjectId(ID))
        none.repository().history.mergeBase(first = MAIN, second = FEATURE) shouldBe Outcome.Success(null)
        val unreadable = strange.repository().history.mergeBase(first = MAIN, second = FEATURE)
        unreadable shouldBe Outcome.Failure(GitFailure.Unreadable)
        found.repository().history.isAncestor(ancestor = MAIN, descendant = FEATURE) shouldBe Outcome.Success(true)
        none.repository().history.isAncestor(ancestor = MAIN, descendant = FEATURE) shouldBe Outcome.Success(false)
        val counts = counted.repository().history.count(first = MAIN, second = FEATURE)
        counts shouldBe Outcome.Success(AheadBehind(ahead = 2, behind = 3))
        counted.repository().history.describe(MAIN, isUsingLightweightTags = true) shouldBe Outcome.Success("v1-2-gabc")
        counted.lines().filter { line -> line.startsWith("rev-list") || line.startsWith("describe") } shouldBe listOf(
            "rev-list --left-right --count --end-of-options main...feature --",
            "describe --tags --end-of-options main",
        )
        found.lines().filter { line -> line.startsWith(MERGE_BASE) } shouldBe listOf(
            "merge-base --end-of-options main feature",
            "merge-base --is-ancestor --end-of-options main feature",
        )
        AheadBehind(ahead = 2, behind = 3).toString() shouldBe "AheadBehind(ahead=2, behind=3)"
    }

    test("blame reads every line with its commit, author and original path") {
        val launcher = scripted { on(GIT, BLAME, result = TestProcessResults.exited(output = PORCELAIN)) }

        val blamed = launcher.repository().history.blame(FILE, MAIN, lines = 1..3)

        val lines = (blamed as Outcome.Success).value
        lines.map { line -> line.text } shouldBe listOf("first", "second", "")
        lines.map { line -> line.originalPath } shouldBe listOf("a b.txt", "a b.txt", FILE)
        lines.map { line -> line.author.name } shouldBe listOf(AUTHOR, AUTHOR, "Bob")
        lines[2].line shouldBe THIRD
        lines[2].originalLine shouldBe 1
        lines[0].author.at shouldBe Instant.fromEpochSeconds(SECONDS)
        launcher.lines().last() shouldBe "blame --porcelain -L 1,3 main -- a.txt"
        lines[0].toString() shouldBe "BlameLine(1, commit=$ID, originalLine=1, \"a b.txt\", ${lines[0].author})"
        (lines[0] == lines[1]) shouldBe false
        lines[0].hashCode() shouldBe lines[0].hashCode()
    }

    test("blame refuses output it cannot read and ranges that make no sense") {
        val refused = listOf(
            "nonsense\n",
            records(SINGLE, "${TAB}no author"),
            records(SINGLE, "author A", "author-mail <a>", "author-time 1"),
            records(SINGLE, "author A", "author-mail <a>", "author-time x", "filename a", "${TAB}x"),
        )
        refused.forEach { output ->
            val launcher = scripted { on(GIT, BLAME, result = TestProcessResults.exited(output = output)) }
            launcher.repository().history.blame(FILE) shouldBe Outcome.Failure(GitFailure.Unreadable)
        }
        val history = scripted().repository().history

        shouldThrow<IllegalArgumentException> { history.blame(FILE, lines = 0..1) }
        shouldThrow<IllegalArgumentException> { history.blame(FILE, lines = IntRange(start = 2, endInclusive = 1)) }
        history.toString() shouldBe "History"
    }
})

private fun records(vararg lines: String): String = lines.joinToString(separator = "\n", postfix = "\n")
