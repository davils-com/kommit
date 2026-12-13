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

import com.davils.knot.testing.ScriptedLauncher
import com.davils.knot.testing.TestProcessResults
import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.fixture.GIT
import com.davils.kommit.core.fixture.lines
import com.davils.kommit.core.fixture.repository
import com.davils.kommit.core.fixture.scripted
import com.davils.kommit.core.ref.ObjectId
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.getOrNull
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList

private const val U: Char = '\u001f'
private const val NUL: Char = '\u0000'
private const val FIRST: String = "1111111111111111111111111111111111111111"
private const val SECOND: String = "2222222222222222222222222222222222222222"
private const val IDENTITY: String = "Ada${U}ada@example.com${U}1"
private const val LOG: String = "log"

private suspend fun history(launcher: ScriptedLauncher): History = launcher.repository().history

private fun record(id: String, message: String): String = "$id$U$U$IDENTITY$U$IDENTITY$U$message$NUL"

class StreamTest : FunSpec({
    test("a stream emits every commit git writes") {
        val output = record(id = FIRST, message = "one") + "\n" + record(id = SECOND, message = "two")
        val launcher = scripted { on(GIT, LOG, result = TestProcessResults.exited(output = output)) }

        val stream = history(launcher).stream { maxCount = 2 }
        val commits = stream.toList()

        commits.map { commit -> commit.getOrNull()?.id } shouldBe listOf(ObjectId(FIRST), ObjectId(SECOND))
        launcher.lines() shouldContain
            "log -z --format=%H%x1f%P%x1f%an%x1f%ae%x1f%at%x1f%cn%x1f%ce%x1f%ct%x1f%B --max-count=2 --skip=0 " +
            "--end-of-options --"
    }

    test("a collection that stops early takes what it needs") {
        val output = record(id = FIRST, message = "one") + record(id = SECOND, message = "two")
        val launcher = scripted { on(GIT, LOG, result = TestProcessResults.exited(output = output)) }

        val stream = history(launcher).stream(LogQueryBuilder().build())
        val first = stream.first()

        first.getOrNull()?.id shouldBe ObjectId(FIRST)
    }

    test("a commit that cannot be read ends the stream as unreadable") {
        val output = record(id = FIRST, message = "one") + "nonsense$NUL" + record(id = SECOND, message = "two")
        val launcher = scripted { on(GIT, LOG, result = TestProcessResults.exited(output = output)) }

        val stream = history(launcher).stream { }
        val commits = stream.toList()

        commits.size shouldBe 2
        commits.last() shouldBe Outcome.Failure(GitFailure.Unreadable)
    }

    test("a failure of git is the last element") {
        val error = "fatal: bad revision 'x'\n"
        val output = record(id = FIRST, message = "one")
        val launcher = scripted {
            on(GIT, LOG, result = TestProcessResults.exited(exitCode = 128, output = output, error = error))
        }

        val stream = history(launcher).stream { }
        val commits = stream.toList()

        commits.size shouldBe 2
        (commits.last() as Outcome.Failure).failure::class shouldBe GitFailure.UnknownRevision::class
    }
})
