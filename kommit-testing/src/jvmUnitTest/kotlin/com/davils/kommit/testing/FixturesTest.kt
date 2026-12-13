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

package com.davils.kommit.testing

import com.davils.kommit.core.ConfigKey
import com.davils.kommit.core.Git
import com.davils.kommit.core.merge.RepositoryOperation
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.ref.RemoteName
import com.davils.kommit.core.ref.Revision
import com.davils.kore.core.outcome.getOrNull
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.io.buffered
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readString
import java.io.File

private const val HELLO: String = "hello"
private const val FEATURE: String = "feature"
private const val FIRST: String = "first"
private const val README: String = "README.md"
private const val ORIGIN: String = "origin"

private fun isolatedGit(scope: CoroutineScope, dispatcher: CoroutineDispatcher = Dispatchers.IO): Git =
    TestGit.create(scope, dispatcher)

class FixturesTest : FunSpec({
    val scope = CoroutineScope(Job())
    val git = isolatedGit(scope)

    afterSpec { scope.cancel() }

    test("a fixture holds its files, commits, branches and tags") {
        val repository = git.fixture(tempdir().absolutePath) {
            val written = file(path = "docs/README.md", text = HELLO)
            val source = SystemFileSystem.source(written).buffered()
            source.use { buffered -> buffered.readString() } shouldBe HELLO
            commit(FIRST)
            branch(FEATURE)
            tag("v1.0.0")
            toString() shouldStartWith "FixtureBuilder(Repository("
        }

        val history = requireNotNull(repository.log().getOrNull())
        val branches = requireNotNull(repository.branches.list().getOrNull())
        val tags = requireNotNull(repository.tags.list().getOrNull())

        history.single().author.email shouldBe FixtureBuilder.SIGNATURE.email
        branches.map { branch -> branch.name } shouldBe listOf(RefName(FEATURE), RefName(FixtureBuilder.MAIN))
        tags.single().name shouldBe RefName("v1.0.0")
        repository.config.get(ConfigKey("commit.gpgsign")).getOrNull() shouldBe "false"
    }

    test("a fixture merges, tags with a message, conflicts, adds remotes and stashes") {
        val origin = git.fixture(tempdir().absolutePath, isBare = true)
        val repository = git.fixture(tempdir().absolutePath) {
            file(path = README, text = HELLO)
            commit(FIRST)
            checkout(FEATURE, isCreating = true)
            file(path = "feature.txt", text = HELLO)
            commit(FEATURE)
            checkout(FixtureBuilder.MAIN)
            val merged = merge(FEATURE)
            val log = requireNotNull(repository.log().getOrNull())
            log.first().id shouldBe merged
            annotatedTag(name = "v1", message = "release")
            remote(name = ORIGIN, url = origin.root)
            file(path = README, text = "draft")
            val stashed = stash("draft")
            val stashes = requireNotNull(repository.stashes.list().getOrNull())
            stashes.single().id shouldBe stashed
            conflict(path = README, ours = "ours", theirs = "theirs") shouldBe listOf(README)
        }

        val tags = requireNotNull(repository.tags.list().getOrNull())
        val remotes = requireNotNull(repository.remotes.list().getOrNull())
        val operation = repository.operations.current().getOrNull()

        operation shouldBe RepositoryOperation.Merging
        tags.single().isAnnotated shouldBe true
        remotes.single().name shouldBe RemoteName(ORIGIN)
    }

    test("a fixture fails when a merge or a conflict does not happen as declared") {
        shouldThrow<IllegalStateException> {
            git.fixture(tempdir().absolutePath) {
                commit(FIRST)
                branch(FEATURE)
                merge(FEATURE)
            }
        }
        shouldThrow<IllegalStateException> {
            git.fixture(tempdir().absolutePath) {
                file(path = README, text = HELLO)
                commit(FIRST)
                conflict(path = README, ours = HELLO, theirs = HELLO)
            }
        }
        shouldThrow<IllegalStateException> {
            git.fixture(tempdir().absolutePath) {
                commit(FIRST)
                stash("nothing")
            }
        }
        shouldThrow<IllegalStateException> {
            git.fixture(tempdir().absolutePath) {
                commit(FIRST)
                repository.checkout(Revision("HEAD"))
                conflict(path = README, ours = HELLO, theirs = FIRST)
            }
        }
    }

    test("a bare fixture has no working tree") {
        val repository = git.fixture(tempdir().absolutePath, isBare = true)

        repository.isBare shouldBe true
    }

    test("a fixture fails the test when git fails") {
        val file = File(tempdir(), "file")
        file.writeText("not a directory")

        shouldThrow<IllegalStateException> { git.fixture(file.absolutePath) }
        val repository = git.fixture(tempdir().absolutePath)
        shouldThrow<IllegalStateException> {
            git.fixture(repository.root) { branch(FEATURE) }
        }
    }
})
