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

package com.davils.kommit.core.submodule

import com.davils.knot.testing.TestProcessResults
import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.fixture.GIT
import com.davils.kommit.core.fixture.lines
import com.davils.kommit.core.fixture.repository
import com.davils.kommit.core.fixture.scripted
import com.davils.kommit.core.internal.parseGitlinks
import com.davils.kommit.core.internal.parseSubmodules
import com.davils.kommit.core.ref.ObjectId
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

private const val ID: String = "1111111111111111111111111111111111111111"
private const val ZERO: String = "0000000000000000000000000000000000000000"
private const val LIB: String = "lib/a (x)"
private const val OTHER: String = "other"
private const val NESTED: String = "lib/a"
private const val SUBMODULE: String = "submodule"
private const val GITLINK: String = "160000"
private const val LS_FILES: String = "ls-files"
private val GITLINKS: Set<String> = setOf(LIB, OTHER, NESTED)

private fun stage(mode: String, path: String): String = "$mode $ID 0\t$path\u0000"

class SubmodulesTest : FunSpec({
    test("gitlinks are read from the index and other entries are skipped") {
        val output = listOf(
            stage(mode = "100644", path = ".gitmodules"),
            stage(mode = GITLINK, path = LIB),
            stage(mode = GITLINK, path = OTHER),
        ).joinToString(separator = "")

        parseGitlinks(output) shouldBe setOf(LIB, OTHER)
        parseGitlinks("$GITLINK $ID 0\u0000") shouldBe null
    }

    test("the status of submodules is read against the gitlinks") {
        val output = listOf(
            " $ID $LIB (heads/main)",
            "+$ID $OTHER (v1-2-gabc)",
            "-$ID $NESTED",
            "U$ZERO $OTHER",
        ).joinToString(separator = "\n", postfix = "\n")

        parseSubmodules(output, GITLINKS) shouldBe listOf(
            Submodule(path = LIB, commit = ObjectId(ID), state = SubmoduleState.Current),
            Submodule(path = OTHER, commit = ObjectId(ID), state = SubmoduleState.Modified),
            Submodule(path = NESTED, commit = ObjectId(ID), state = SubmoduleState.Uninitialized),
            Submodule(path = OTHER, commit = null, state = SubmoduleState.Conflicted),
        )
    }

    test("status lines that cannot be read are refused") {
        listOf(
            "?$ID $OTHER",
            " nonsense $OTHER",
            " $ID unknown",
            " $ID $OTHER (open",
            " $ID",
        ).forEach { line -> parseSubmodules(line, GITLINKS) shouldBe null }
    }

    test("list and update build their command lines") {
        val launcher = scripted {
            on(GIT, LS_FILES, result = TestProcessResults.exited(output = stage(mode = GITLINK, path = OTHER)))
            on(GIT, SUBMODULE, "status", result = TestProcessResults.exited(output = " $ID $OTHER\n"))
        }
        val submodules = launcher.repository().submodules

        val listed = submodules.list()
        submodules.update()
        submodules.update(paths = listOf(OTHER), isInitializing = false, isRecursive = true)

        listed shouldBe Outcome.Success(listOf(Submodule(OTHER, ObjectId(ID), SubmoduleState.Current)))
        val lines = launcher.lines()
        lines shouldContain "ls-files --stage -z"
        lines shouldContain "submodule status --"
        lines shouldContain "submodule update --quiet --init --"
        lines shouldContain "submodule update --quiet --recursive -- $OTHER"
        launcher.commands.last().timeout shouldNotBe launcher.commands.first().timeout
    }

    test("an unreadable status fails and paths that break a limit throw") {
        val launcher = scripted {
            on(GIT, LS_FILES, result = TestProcessResults.exited(output = ""))
            on(GIT, SUBMODULE, "status", result = TestProcessResults.exited(output = " $ID $OTHER\n"))
        }
        val submodules = launcher.repository().submodules

        submodules.list() shouldBe Outcome.Failure(GitFailure.Unreadable)
        shouldThrow<IllegalArgumentException> { submodules.update(paths = listOf("")) }
        submodules.toString() shouldBe "Submodules"
    }

    test("a submodule shows its path escaped") {
        HostileFragments.all.forEach { fragment ->
            isSafeToShow(Submodule(fragment, null, SubmoduleState.Conflicted).toString()) shouldBe true
        }
        val submodule = Submodule(OTHER, ObjectId(ID), SubmoduleState.Current)
        submodule.toString() shouldBe "Submodule(\"$OTHER\", commit=$ID, Current)"
        Submodule(OTHER, null, SubmoduleState.Conflicted).toString() shouldBe
            "Submodule(\"$OTHER\", commit=none, Conflicted)"
        submodule.hashCode() shouldBe Submodule(OTHER, ObjectId(ID), SubmoduleState.Current).hashCode()
        submodule shouldNotBe Submodule(OTHER, null, SubmoduleState.Conflicted)
    }
})
