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

import com.davils.kommit.core.fixture.isFailed
import com.davils.kommit.core.fixture.isolatedGit
import com.davils.kommit.core.fixture.only
import com.davils.kommit.core.fixture.rawGit
import com.davils.kommit.core.fixture.value
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.ref.RemoteUrl
import com.davils.kommit.core.ref.Revision
import com.davils.kommit.core.submodule.SubmoduleState
import com.davils.kommit.testing.fixture
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import java.io.File

private const val README: String = "README.md"
private const val LIBRARY: String = "lib/a (x)"
private const val SUBMODULE: String = "submodule"
private const val QUIET: String = "--quiet"
private const val CLONE: String = "clone"
private const val ALLOW_FILE: String = "-c"
private const val FILE_ALLOWED: String = "protocol.file.allow=always"
private val MAIN: RefName = RefName("main")
private val FEATURE: RefName = RefName("feature")

class ModulesIntegrationTest : FunSpec({
    val scope = CoroutineScope(Job())
    val git = isolatedGit(scope)
    afterSpec { scope.cancel() }

    suspend fun single(text: String): Repository = git.fixture(tempdir().absolutePath) {
        file(path = README, text = text)
        commit(text)
    }

    suspend fun withSubmodule(): Repository {
        val library = single("library")
        val parent = single("parent")
        val parentRoot = File(parent.root)
        rawGit(parentRoot, ALLOW_FILE, FILE_ALLOWED, SUBMODULE, "add", QUIET, library.root, LIBRARY)
        rawGit(parentRoot, "commit", QUIET, "-m", "submodule")
        return parent
    }

    test("submodules are listed as not initialized, current and modified") {
        val parent = withSubmodule()
        val clone = git.clone(RemoteUrl("file://${parent.root}"), File(tempdir(), CLONE).absolutePath).value()

        val before = clone.submodules.list().value()
        rawGit(File(clone.root), ALLOW_FILE, FILE_ALLOWED, SUBMODULE, "update", "--init", QUIET)
        val after = clone.submodules.list().value()
        git.fixture(File(clone.root, LIBRARY).absolutePath) {
            file(path = README, text = "changed")
            commit("changed")
        }
        val changed = clone.submodules.list().value()

        before.map { submodule -> submodule.path to submodule.state } shouldContainExactly
            listOf(LIBRARY to SubmoduleState.Uninitialized)
        after.single().state shouldBe SubmoduleState.Current
        after.single().commit shouldBe before.single().commit
        changed.single().state shouldBe SubmoduleState.Modified
    }

    test("a submodule over a local path is refused, as git protects it") {
        val parent = withSubmodule()
        val url = RemoteUrl("file://${parent.root}")
        val clone = git.clone(url, File(tempdir(), CLONE).absolutePath).value()

        val updated = clone.submodules.update()
        val recursive = git.clone(url, File(tempdir(), "recursive").absolutePath) { isRecursingSubmodules = true }

        updated.isFailed() shouldBe true
        recursive.isFailed() shouldBe true
    }

    test("worktrees are added, listed, removed and pruned") {
        val repository = single("one")
        val detached = File(tempdir(), "detached wt").absolutePath
        val created = File(tempdir(), "created").absolutePath
        val gone = File(tempdir(), "gone").absolutePath
        val newest = repository.history.log { maxCount = 1 }
        val head = newest.only().id

        repository.worktrees.add(detached).value()
        val worktrees = repository.worktrees
        worktrees.add(path = created, branch = FEATURE, isCreatingBranch = true, start = Revision("HEAD")).value()
        repository.worktrees.add(gone).value()
        val removed = File(gone).canonicalPath
        File(gone).deleteRecursively()
        val listed = repository.worktrees.list().value()
        repository.worktrees.remove(detached).value()
        repository.worktrees.prune().value()
        val remaining = repository.worktrees.list().value()

        listed.first().branch shouldBe MAIN
        listed.map { worktree -> worktree.branch } shouldContainExactlyInAnyOrder listOf(MAIN, null, FEATURE, null)
        listed.map { worktree -> worktree.head } shouldContainExactly listOf(head, head, head, head)
        val spelledByGit = listed.single { worktree -> worktree.isPrunable }.path
        File(spelledByGit).canonicalPath shouldBe removed
        remaining.map { worktree -> File(worktree.path).canonicalPath } shouldContainExactly
            listOf(File(repository.root).canonicalPath, File(created).canonicalPath)
    }
})
