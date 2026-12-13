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

import com.davils.kommit.core.fixture.failure
import com.davils.kommit.core.fixture.first
import com.davils.kommit.core.fixture.isEmpty
import com.davils.kommit.core.fixture.isFailed
import com.davils.kommit.core.fixture.isolatedGit
import com.davils.kommit.core.fixture.only
import com.davils.kommit.core.fixture.read
import com.davils.kommit.core.fixture.value
import com.davils.kommit.core.fixture.write
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.ref.RemoteName
import com.davils.kommit.core.ref.RemoteUrl
import com.davils.kommit.core.ref.Revision
import com.davils.kommit.core.ref.UpdateStatus
import com.davils.kommit.core.status.FileState
import com.davils.kommit.testing.FixtureBuilder
import com.davils.kommit.testing.fixture
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import java.io.File

private const val README: String = "README.md"
private const val A: String = "a.txt"
private const val B: String = "b.txt"
private const val C: String = "c.txt"
private const val MISSING: String = "missing.txt"
private const val SECOND: String = "second"
private const val EDITED: String = """one
three
four
"""
private val STABLE: String = "content that stays the same\n".repeat(5)
private const val FIRST: String = "first"
private const val ONE: String = "one\n"
private const val CHANGED: String = "changed\n"
private const val TOPIC_NAME: String = "topic"
private val HEAD: Revision = Revision("HEAD")
private val MAIN: RefName = RefName("main")
private val FEATURE: RefName = RefName("feature")
private val TOPIC: RefName = RefName(TOPIC_NAME)
private val ORIGIN: RemoteName = RemoteName("origin")

class RepositoryIntegrationTest : FunSpec({
    val scope = CoroutineScope(Job())
    val git = isolatedGit(scope)

    afterSpec { scope.cancel() }

    context("the working tree") {
        test("stages, commits and reads the history") {
            val repository = git.fixture(tempdir().absolutePath)
            repository.write(path = README, text = ONE)

            val untracked = repository.status().value()
            repository.add(listOf(README)).value()
            val staged = repository.status().value()
            val id = repository.commit(message = "first\n\nbody", author = FixtureBuilder.SIGNATURE).value()
            val commit = repository.log().only()
            val clean = repository.status().value()

            untracked.entries.single().staged shouldBe FileState.Untracked
            staged.entries.single().staged shouldBe FileState.Added
            commit.id shouldBe id
            commit.subject shouldBe FIRST
            commit.author.name shouldBe FixtureBuilder.SIGNATURE.name
            repository.resolve(HEAD).value() shouldBe id
            clean.isClean shouldBe true
            clean.branch.branch shouldBe MAIN
            repository.commit("again").failure() shouldBe GitFailure.NothingToCommit
        }

        test("diffs the working tree, the index and revisions") {
            val repository = git.fixture(tempdir().absolutePath) {
                file(path = README, text = "one\ntwo\n")
                commit(FIRST)
            }
            repository.write(path = README, text = EDITED)

            val unstaged = repository.diff().only()
            repository.addAll().value()
            val staged = repository.diff(isStaged = true).only()
            repository.commit(SECOND).value()
            val between = repository.diff(from = Revision("HEAD~1"), to = HEAD).value()
            val history = repository.log(maxCount = 1, paths = listOf(README)).value()

            unstaged.additions shouldBe 2
            unstaged.deletions shouldBe 1
            staged.path shouldBe README
            between.single().path shouldBe README
            repository.diff(paths = listOf(MISSING)).isEmpty() shouldBe true
            history.single().subject shouldBe SECOND
        }

        test("detects renames and removes files from the index") {
            val repository = git.fixture(tempdir().absolutePath) {
                file(path = A, text = STABLE)
                file(path = B, text = B)
                commit(FIRST)
            }
            File(repository.root, A).renameTo(File(repository.root, C))
            repository.addAll().value()
            repository.remove(listOf(B), isKeepingFiles = true).value()

            val changes = repository.diff(isStaged = true).value()
            val entries = repository.status().value().entries

            changes.single { change -> change.path == C }.previousPath shouldBe A
            File(repository.root, B).exists() shouldBe true
            entries.single { entry -> entry.path == C }.staged shouldBe FileState.Renamed
            entries.single { entry -> entry.staged == FileState.Deleted }.path shouldBe B
        }

        test("stashes changes and pops them back") {
            val repository = git.fixture(tempdir().absolutePath) {
                file(path = README, text = ONE)
                commit(FIRST)
            }

            repository.stashes.push().value() shouldBe null
            repository.write(path = README, text = CHANGED)
            val saved = repository.stashes.push("work in progress").value()
            repository.read(README) shouldBe ONE
            val entries = repository.stashes.list().value()
            entries.map { entry -> entry.id to entry.message } shouldBe listOf(saved to "work in progress")
            repository.stashes.pop().value()

            repository.read(README) shouldBe CHANGED
            repository.stashes.list().value() shouldBe emptyList()
            repository.stashes.pop().isFailed() shouldBe true
        }
    }

    context("refs") {
        test("creates, checks out and deletes branches") {
            val repository = git.fixture(tempdir().absolutePath) {
                file(path = README, text = ONE)
                commit(FIRST)
            }

            repository.branches.create(FEATURE).value()
            val duplicate = repository.branches.create(FEATURE).failure()
            val listed = repository.branches.list().value()
            repository.branches.checkout(FEATURE).value()
            repository.branches.checkout(TOPIC, isCreating = true).value()
            val current = repository.status().value().branch
            git.fixture(repository.root) {
                file(path = "topic.txt", text = "x")
                commit("topic work")
            }
            repository.branches.checkout(MAIN).value()
            val unmerged = repository.branches.delete(TOPIC).failure()
            repository.branches.delete(TOPIC, isForced = true).value()
            repository.branches.delete(FEATURE).value()
            val remaining = repository.branches.list().value()

            duplicate.shouldBeInstanceOf<GitFailure.AlreadyExists>()
            listed.map { branch -> branch.name to branch.isCurrent } shouldBe listOf(FEATURE to false, MAIN to true)
            current.branch shouldBe TOPIC
            unmerged.shouldBeInstanceOf<GitFailure.Conflict>()
            remaining.map { branch -> branch.name } shouldBe listOf(MAIN)
            repository.branches.checkout(RefName("nope")).isFailed() shouldBe true
        }

        test("creates and deletes lightweight and annotated tags") {
            val repository = git.fixture(tempdir().absolutePath) {
                file(path = README, text = ONE)
                commit(FIRST)
            }
            val head = repository.resolve(HEAD).value()

            repository.tags.create(RefName("v1")).value()
            repository.tags.create(RefName("v2"), target = HEAD, message = "release two").value()
            val tags = repository.tags.list().value()
            val duplicate = repository.tags.create(RefName("v1")).failure()
            repository.tags.delete(RefName("v1")).value()
            val missing = repository.tags.delete(RefName("v1")).failure()
            val remaining = repository.tags.list().value()

            tags.map { tag -> tag.name.value to tag.target } shouldBe listOf("v1" to head, "v2" to head)
            duplicate.shouldBeInstanceOf<GitFailure.AlreadyExists>()
            missing.shouldBeInstanceOf<GitFailure.UnknownRevision>()
            remaining.single().name shouldBe RefName("v2")
        }

        test("reads, sets and removes configuration values") {
            val repository = git.fixture(tempdir().absolutePath)
            val key = ConfigKey("kommit.answer")
            val config = repository.config

            config.get(key).value() shouldBe null
            config.set(key, "-42 with spaces").value()
            config.get(key).value() shouldBe "-42 with spaces"
            config.unset(key).value()
            config.unset(key).value()
            config.get(key).value() shouldBe null
        }
    }

    context("remotes") {
        test("clone, push, fetch and pull between repositories") {
            val remote = git.fixture(tempdir().absolutePath, isBare = true)
            val url = RemoteUrl(remote.root)
            val first = git.fixture(tempdir().absolutePath) {
                file(path = README, text = ONE)
                commit(FIRST)
            }
            first.remotes.add(ORIGIN, url).value()
            val remotes = first.remotes.list().value()
            val created = first.remotes.push(ORIGIN, MAIN, isSettingUpstream = true).value()

            val clone = git.clone(url, File(tempdir(), "clone").absolutePath).value()
            git.fixture(clone.root) {
                file(path = "second.txt", text = "two\n")
                commit(SECOND)
            }
            val forward = clone.remotes.push(ORIGIN).value()
            first.remotes.fetch(ORIGIN, isPruning = true).value()
            val status = first.status().value()
            val behind = status.branch.behind
            first.remotes.pull().value()
            val pulled = first.log().first()

            remotes.single().url shouldBe url
            created.updates.single().status shouldBe UpdateStatus.Created
            forward.updates.single().status shouldBe UpdateStatus.FastForward
            behind shouldBe 1
            pulled.subject shouldBe SECOND
        }

        test("a push that is not a fast-forward is rejected until the clone rebases") {
            val remote = git.fixture(tempdir().absolutePath, isBare = true)
            val url = RemoteUrl(remote.root)
            val first = git.fixture(tempdir().absolutePath) {
                file(path = README, text = ONE)
                commit(FIRST)
            }
            first.remotes.add(ORIGIN, url).value()
            first.remotes.push(ORIGIN, MAIN, isSettingUpstream = true).value()
            val clone = git.clone(url, File(tempdir(), "clone").absolutePath).value()
            git.fixture(first.root) {
                file(path = "third.txt", text = "three\n")
                commit("third")
            }
            first.remotes.push(ORIGIN, MAIN).value()
            git.fixture(clone.root) {
                file(path = "fourth.txt", text = "four\n")
                commit("fourth")
            }

            val rejected = clone.remotes.push(ORIGIN, MAIN).failure()
            val diverged = clone.remotes.pull(ORIGIN, MAIN).failure()
            clone.remotes.pull(ORIGIN, MAIN, strategy = PullStrategy.Rebase).value()
            clone.remotes.push(ORIGIN, MAIN, isForcedWithLease = true).value()
            first.remotes.remove(ORIGIN).value()

            rejected.shouldBeInstanceOf<GitFailure.Rejected>().refs shouldBe listOf("refs/heads/main")
            diverged.shouldBeInstanceOf<GitFailure>()
            first.remotes.list().isEmpty() shouldBe true
        }
    }

    context("failures") {
        test("tell what went wrong") {
            val empty = git.fixture(tempdir().absolutePath)
            val outside = tempdir().absolutePath
            val missing = File(tempdir(), "x").absolutePath

            val notRepository = git.open(outside).failure()
            val noHistory = empty.log().failure()
            val noFile = empty.add(listOf(MISSING)).failure()
            val noRemote = git.clone(RemoteUrl("/kommit/does/not/exist"), missing).failure()
            val version = git.version().value()

            notRepository shouldBe GitFailure.NotARepository
            noHistory.shouldBeInstanceOf<GitFailure.UnknownRevision>()
            noFile.shouldBeInstanceOf<GitFailure.UnknownRevision>()
            noRemote.shouldBeInstanceOf<GitFailure.UnknownRevision>()
            empty.branches.list().isEmpty() shouldBe true
            val status = empty.status().value()
            status.branch.head shouldBe null
            (version >= GitVersion.MINIMUM) shouldBe true
        }
    }
})
