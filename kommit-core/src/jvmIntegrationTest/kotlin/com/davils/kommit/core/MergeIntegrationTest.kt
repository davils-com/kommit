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
import com.davils.kommit.core.fixture.read
import com.davils.kommit.core.fixture.value
import com.davils.kommit.core.fixture.write
import com.davils.kommit.core.merge.MergeMode
import com.davils.kommit.core.merge.MergeResult
import com.davils.kommit.core.merge.RepositoryOperation
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.ref.Revision
import com.davils.kommit.core.status.ConflictKind
import com.davils.kommit.testing.fixture
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel

private const val README: String = "README.md"
private const val OTHER: String = "other.txt"
private const val BASE: String = "base\n"
private const val OURS: String = "ours\n"
private const val THEIRS: String = "theirs\n"
private const val RESOLVED: String = "resolved\n"
private const val FEATURE: String = "feature"
private const val JOINED: String = "Join the feature"
private const val BASE_SUBJECT: String = "base"
private const val MAIN: String = "main"
private val FEATURE_REVISION: Revision = Revision(FEATURE)

class MergeIntegrationTest : FunSpec({
    val scope = CoroutineScope(Job())
    val git = isolatedGit(scope)
    afterSpec { scope.cancel() }

    suspend fun diverged(): Repository = git.fixture(tempdir().absolutePath) {
        file(path = README, text = BASE)
        commit(BASE_SUBJECT)
        checkout(FEATURE, isCreating = true)
        file(path = README, text = THEIRS)
        commit(THEIRS)
        checkout(MAIN)
        file(path = README, text = OURS)
        commit(OURS)
    }

    test("a merge that conflicts stops, reports the conflict and can be aborted") {
        val repository = diverged()

        val merged = repository.merge(FEATURE_REVISION).value()

        merged shouldBe MergeResult.Conflicted(listOf(README))
        repository.operations.current().value() shouldBe RepositoryOperation.Merging
        val conflicts = repository.status().value().conflicts
        conflicts.single().conflict shouldBe ConflictKind.BothModified
        repository.operations.abort().value()
        repository.operations.current().value() shouldBe null
        repository.read(README) shouldBe OURS
    }

    test("a merge resumes once its conflicts are resolved and keeps its message") {
        val repository = diverged()
        repository.merge(FEATURE_REVISION, message = JOINED).value()

        repository.write(path = README, text = RESOLVED)
        repository.add(listOf(README)).value()
        val resumed = repository.operations.resume().value()

        resumed.shouldBeInstanceOf<MergeResult.Merged>()
        repository.operations.current().value() shouldBe null
        val history = repository.log(maxCount = 1).value()
        history.single().parents.size shouldBe 2
    }

    test("a merge fast-forwards, merges with its message or finds nothing to do") {
        val repository = git.fixture(tempdir().absolutePath) {
            file(path = README, text = BASE)
            commit(BASE_SUBJECT)
            checkout(FEATURE, isCreating = true)
            file(path = OTHER, text = THEIRS)
            commit(THEIRS)
            checkout(MAIN)
        }

        val forwarded = repository.merge(FEATURE_REVISION).value()
        val unchanged = repository.merge(FEATURE_REVISION).value()

        forwarded.shouldBeInstanceOf<MergeResult.FastForwarded>()
        unchanged shouldBe MergeResult.UpToDate
        repository.merge(Revision("nope")).isFailed() shouldBe true
    }

    test("a merge commit carries the message from the standard input") {
        val repository = git.fixture(tempdir().absolutePath) {
            file(path = README, text = BASE)
            commit(BASE_SUBJECT)
            checkout(FEATURE, isCreating = true)
            file(path = OTHER, text = THEIRS)
            commit(THEIRS)
            checkout(MAIN)
        }

        val merged = repository.merge(FEATURE_REVISION, MergeMode.NoFastForward, JOINED).value()

        val history = repository.log(maxCount = 1).value()
        val head = history.single()
        merged shouldBe MergeResult.Merged(head.id)
        head.message shouldBe JOINED
    }

    test("a rebase that conflicts resumes after the conflict is resolved") {
        val repository = diverged()

        val rebased = repository.rebase(FEATURE_REVISION).value()

        rebased shouldBe MergeResult.Conflicted(listOf(README))
        repository.operations.current().value() shouldBe RepositoryOperation.Rebasing
        repository.write(path = README, text = RESOLVED)
        repository.add(listOf(README)).value()
        val resumed = repository.operations.resume().value()
        resumed.shouldBeInstanceOf<MergeResult.Merged>()
        repository.operations.current().value() shouldBe null
        repository.read(README) shouldBe RESOLVED
    }

    test("a cherry-pick and a revert add commits or stop at a conflict") {
        val repository = diverged()
        val theirs = repository.resolve(FEATURE_REVISION).value()

        val picked = repository.cherryPick(listOf(Revision(theirs.value))).value()

        picked shouldBe MergeResult.Conflicted(listOf(README))
        repository.operations.current().value() shouldBe RepositoryOperation.CherryPicking
        repository.operations.skip().value() shouldBe MergeResult.UpToDate
        repository.operations.current().value() shouldBe null
        val reverted = repository.revert(listOf(Revision("HEAD"))).value()
        reverted.shouldBeInstanceOf<MergeResult.Merged>()
        repository.read(README) shouldBe BASE
    }

    test("a stash entry that conflicts is kept and reported") {
        val repository = diverged()
        repository.write(path = README, text = RESOLVED)
        repository.stashes.push().value()
        repository.merge(FEATURE_REVISION).value()
        repository.operations.abort().value()
        repository.branches.checkout(RefName(FEATURE)).value()

        val popped = repository.stashes.pop().value()

        popped shouldBe MergeResult.Conflicted(listOf(README))
        val entries = repository.stashes.list().value()
        entries.size shouldBe 1
    }
})
