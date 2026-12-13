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

import com.davils.knot.testing.TestProcessResults
import com.davils.kommit.core.fixture.GIT
import com.davils.kommit.core.fixture.lines
import com.davils.kommit.core.fixture.repository
import com.davils.kommit.core.fixture.scripted
import com.davils.kommit.core.ref.Revision
import com.davils.kore.core.outcome.Outcome
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val FILE: String = "a.txt"
private const val CLEAN: String = "clean"
private val MAIN: Revision = Revision("main")

class WorkingTreeTest : FunSpec({
    test("reset, restore, move and a detached checkout build their command lines") {
        val launcher = scripted()
        val repository = launcher.repository()

        ResetMode.entries.forEach { mode -> repository.reset(MAIN, mode) }
        repository.reset()
        repository.restore(listOf(FILE))
        repository.restore(paths = listOf(FILE), source = MAIN, isStaged = true, isWorkingTree = false)
        repository.move(from = FILE, to = "b.txt")
        repository.checkout(MAIN)

        val lines = launcher.lines().filterNot { line -> line.startsWith("rev-parse") || line.startsWith("version") }
        lines shouldBe listOf(
            "reset --quiet --soft --end-of-options main --",
            "reset --quiet --mixed --end-of-options main --",
            "reset --quiet --hard --end-of-options main --",
            "reset --quiet --keep --end-of-options main --",
            "reset --quiet --mixed --end-of-options HEAD --",
            "restore --worktree -- a.txt",
            "restore --source=main --staged -- a.txt",
            "mv -- a.txt b.txt",
            "switch --quiet --detach --end-of-options main",
        )
    }

    test("restore needs a path and a place, and move needs valid paths") {
        val repository = scripted().repository()

        shouldThrow<IllegalArgumentException> { repository.restore(emptyList()) }
        shouldThrow<IllegalArgumentException> { repository.restore(listOf(FILE), isWorkingTree = false) }
        shouldThrow<IllegalArgumentException> { repository.move(from = "", to = FILE) }
    }

    test("clean lists what it removes, unquoted, and skips nested repositories") {
        val output = listOf(
            "Would remove d/",
            """Would remove "q\"t"""",
            """Would remove "\303\274"""",
            "Would skip repository n/",
        ).joinToString(separator = "\n", postfix = "\n")
        val launcher = scripted { on(GIT, CLEAN, result = TestProcessResults.exited(output = output)) }
        val repository = launcher.repository()

        val removed = repository.clean(isDirectories = true, isIgnored = true, isDryRun = true)
        repository.clean()

        removed shouldBe Outcome.Success(listOf("d/", "q\"t", "\u00fc"))
        launcher.lines().filter { line -> line.startsWith(CLEAN) } shouldBe listOf(
            "clean --dry-run -d -x",
            "clean --force",
        )
    }

    test("clean output that cannot be read fails as unreadable") {
        val launcher = scripted { on(GIT, CLEAN, result = TestProcessResults.exited(output = "Removed x\n")) }

        launcher.repository().clean() shouldBe Outcome.Failure(GitFailure.Unreadable)
    }
})
