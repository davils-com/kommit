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

import com.davils.knot.testing.ScriptedLauncher
import com.davils.knot.testing.TestProcessResults
import com.davils.kommit.core.diff.DiffOptionsBuilder
import com.davils.kommit.core.fixture.GIT
import com.davils.kommit.core.fixture.MAIN
import com.davils.kommit.core.fixture.repository
import com.davils.kommit.core.fixture.scripted
import com.davils.kommit.core.history.LogQueryBuilder
import com.davils.kommit.core.internal.parseAheadBehind
import com.davils.kommit.core.internal.parseDescription
import com.davils.kommit.core.ref.Revision
import com.davils.kommit.core.transfer.CloneFilter
import com.davils.kommit.core.transfer.CloneOptionsBuilder
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.validation.report.ValidationException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlin.time.Instant

private const val FLOOD: Int = 64
private val V1: Revision = Revision("v1")
private val HEAD: Revision = Revision("HEAD")

class TextTest : FunSpec({
    test("options show every value that is set") {
        val clone = CloneOptionsBuilder()
        clone.branch = MAIN
        clone.depth = 1
        clone.filter = CloneFilter.Blobless
        val query = LogQueryBuilder()
        query.range(from = V1, to = HEAD)
        query.author = "Ada"
        query.since = Instant.fromEpochSeconds(1)
        query.until = Instant.fromEpochSeconds(2)
        val diff = DiffOptionsBuilder()
        diff.from = V1
        diff.to = HEAD

        clone.build().toString() shouldBe "CloneOptions(branch=main, depth=1, isBare=false, isSingleBranch=false, " +
            "filter=Blobless, isRecursingSubmodules=false)"
        query.build().toString() shouldContain "author=\"Ada\""
        query.build().toString() shouldContain "until=1970-01-01T00:00:02Z"
        diff.build().toString() shouldContain "from=v1, to=HEAD"
    }

    test("queries beyond the limits are refused") {
        val skipping = LogQueryBuilder()
        skipping.skip = GitLimits.MAX_SKIP + 1
        val wide = LogQueryBuilder()
        wide.paths = List(GitLimits.MAX_PATHS + 1) { "a" }
        val diff = DiffOptionsBuilder()
        diff.paths = List(GitLimits.MAX_PATHS + 1) { "a" }

        shouldThrow<ValidationException> { skipping.build() }
        shouldThrow<ValidationException> { wide.build() }
        shouldThrow<ValidationException> { diff.build() }
    }

    test("a repository whose git directory git does not name cannot be read") {
        val launcher = ScriptedLauncher(fallback = TestProcessResults.exited())
        launcher.on(GIT, "version", result = TestProcessResults.exited(output = "git version 2.47.1"))
        launcher.on(GIT, "rev-parse", result = TestProcessResults.exited(output = "true\n"))

        git(launcher).open("/repo") shouldBe Outcome.Failure(GitFailure.Unreadable)
    }

    test("a transfer whose progress floods the output limit fails") {
        val flood = "Receiving objects: 1\r".repeat(FLOOD)
        val launcher = scripted { on(GIT, "fetch", result = TestProcessResults.exited(error = flood)) }
        val repository = launcher.repository { outputLimit = FLOOD }

        repository.remotes.fetch { } shouldBe Outcome.Failure(GitFailure.OutputExceeded)
    }

    test("counts and descriptions that cannot be read are refused") {
        parseAheadBehind("1\tx\n") shouldBe null
        parseAheadBehind(listOf("1", "2", "3").joinToString(separator = "\t")) shouldBe null
        parseAheadBehind("3\t2\n")?.behind shouldBe 2
        parseDescription("\n") shouldBe null
        parseDescription("a\nb\n") shouldBe null
    }
})
