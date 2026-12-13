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

import com.davils.knot.testing.TestProcessResults
import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.fixture.GIT
import com.davils.kommit.core.fixture.lines
import com.davils.kommit.core.fixture.repository
import com.davils.kommit.core.fixture.scripted
import com.davils.kommit.core.internal.parseOperations
import com.davils.kore.core.outcome.Outcome
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.io.bytestring.decodeToString

private const val ID: String = "1111111111111111111111111111111111111111"
private const val N: Char = '\n'
private const val CAT_FILE: String = "cat-file"
private const val NONE: String = "MERGE_HEAD missing${N}CHERRY_PICK_HEAD missing${N}REVERT_HEAD missing$N"
private const val MERGING: String = "$ID${N}CHERRY_PICK_HEAD missing${N}REVERT_HEAD missing$N"
private const val PICKING: String = "MERGE_HEAD missing$N$ID${N}REVERT_HEAD missing$N"

class OperationsTest : FunSpec({
    test("reads the operation in progress through the standard input of git") {
        val launcher = scripted { on(GIT, CAT_FILE, result = TestProcessResults.exited(output = MERGING)) }
        val operations = launcher.repository().operations

        operations.current() shouldBe Outcome.Success(RepositoryOperation.Merging)
        val command = launcher.commands.last()
        command.arguments shouldBe listOf(CAT_FILE, "--batch-check=%(objectname)")
        command.input?.decodeToString() shouldBe "MERGE_HEAD${N}CHERRY_PICK_HEAD${N}REVERT_HEAD$N"
        operations.toString() shouldBe "Operations"
    }

    test("aborts, resumes and skips the operation in progress") {
        val launcher = scripted { on(GIT, CAT_FILE, result = TestProcessResults.exited(output = PICKING)) }
        val operations = launcher.repository().operations

        operations.abort()
        operations.resume()
        operations.skip()

        launcher.lines().filter { line -> line.startsWith("cherry-pick") } shouldBe listOf(
            "cherry-pick --abort",
            "cherry-pick --continue",
            "cherry-pick --skip",
        )
    }

    test("nothing in progress cannot be aborted, resumed or skipped, nor can a merge be skipped") {
        val idle = scripted { on(GIT, CAT_FILE, result = TestProcessResults.exited(output = NONE)) }.repository()
        val merging = scripted { on(GIT, CAT_FILE, result = TestProcessResults.exited(output = MERGING)) }.repository()
        val none = Outcome.Failure(GitFailure.NoOperationInProgress)

        idle.operations.current() shouldBe Outcome.Success(null)
        idle.operations.abort() shouldBe none
        idle.operations.resume() shouldBe none
        merging.operations.skip() shouldBe none
    }

    test("output that cannot be read fails as unreadable") {
        val launcher = scripted { on(GIT, CAT_FILE, result = TestProcessResults.exited(output = "nonsense")) }

        launcher.repository().operations.current() shouldBe Outcome.Failure(GitFailure.Unreadable)
        parseOperations("$ID$N$ID$N") shouldBe null
        parseOperations("a${N}b${N}c$N") shouldBe null
    }
})
