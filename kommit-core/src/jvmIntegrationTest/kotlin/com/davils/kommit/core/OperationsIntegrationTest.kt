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
import com.davils.kommit.core.history.AheadBehind
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.ref.RemoteName
import com.davils.kommit.core.ref.RemoteUrl
import com.davils.kommit.core.ref.Revision
import com.davils.kommit.core.ref.Tag
import com.davils.kommit.core.ref.TagFetch
import com.davils.kommit.core.ref.TagPush
import com.davils.kommit.core.status.FileState
import com.davils.kommit.core.status.StatusEntry
import com.davils.kommit.testing.fixture
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import java.io.File
import kotlin.time.Instant

private const val README: String = "README.md"
private const val MOVED: String = "MOVED.md"
private const val ONE: String = "one\n"
private const val TWO: String = "two\n"
private const val FIRST: String = "first"
private const val SECOND: String = "second"
private const val FEATURE_NAME: String = "feature"
private const val COMMITS: Int = 3
private const val ORIGIN_MAIN: String = "origin/main"
private const val FAR_FUTURE: Long = 4_000_000_000
private val MAIN: RefName = RefName("main")
private val TRUNK: RefName = RefName("trunk")
private val FEATURE: RefName = RefName(FEATURE_NAME)
private val V1: RefName = RefName("v1")
private val V2: RefName = RefName("v2")
private val LIGHT: RefName = RefName("light")
private val ORIGIN: RemoteName = RemoteName("origin")
private val UPSTREAM: RemoteName = RemoteName("upstream")
private val HEAD: Revision = Revision("HEAD")
private val PARENT: Revision = Revision("HEAD~1")
private val MAIN_REVISION: Revision = Revision(MAIN.value)

class OperationsIntegrationTest : FunSpec({
    val scope = CoroutineScope(Job())
    val git = isolatedGit(scope)
    afterSpec { scope.cancel() }

    suspend fun twoCommits(): Repository = git.fixture(tempdir().absolutePath) {
        file(path = README, text = ONE)
        commit(FIRST)
        file(path = README, text = TWO)
        commit(SECOND)
    }

    context("working tree") {
        test("reset moves the branch and keeps or drops changes as its mode says") {
            val repository = twoCommits()

            repository.reset(PARENT, ResetMode.Soft).value()
            val staged = repository.entries().single()
            repository.reset(mode = ResetMode.Mixed).value()
            val unstaged = repository.entries().single()
            repository.reset(mode = ResetMode.Hard).value()

            staged.staged shouldBe FileState.Modified
            unstaged.unstaged shouldBe FileState.Modified
            repository.read(README) shouldBe ONE
            repository.entries().isEmpty() shouldBe true
        }

        test("restore brings back files from the index or a revision") {
            val repository = twoCommits()
            repository.write(path = README, text = "dirty\n")

            repository.restore(listOf(README)).value()
            val restored = repository.read(README)
            repository.restore(listOf(README), source = PARENT).value()

            restored shouldBe TWO
            repository.read(README) shouldBe ONE
        }

        test("clean lists and removes untracked files, move renames, checkout detaches") {
            val repository = twoCommits()
            repository.write(path = "a b.txt", text = ONE)
            repository.write(path = "ü.txt", text = ONE)

            val listed = repository.clean(isDryRun = true).value()
            val removed = repository.clean().value()
            repository.move(from = README, to = MOVED).value()
            val isMoved = File(repository.root, MOVED).exists()
            repository.reset(mode = ResetMode.Hard).value()
            repository.checkout(PARENT).value()

            listed shouldBe listOf("a b.txt", "ü.txt")
            removed shouldBe listed
            isMoved shouldBe true
            repository.branches.current().value() shouldBe null
        }
    }

    context("branches and tags") {
        test("branches are renamed, report the current one and track an upstream") {
            val remote = git.fixture(tempdir().absolutePath, isBare = true)
            val repository = twoCommits()
            repository.remotes.add(ORIGIN, RemoteUrl(remote.root)).value()
            repository.remotes.push(ORIGIN, MAIN).value()

            repository.branches.rename(from = MAIN, to = TRUNK).value()
            val current = repository.branches.current().value()
            repository.remotes.fetch(ORIGIN).value()
            val tracking = repository.branches.remoteTracking().value()
            repository.branches.setUpstream(TRUNK, ORIGIN, MAIN).value()
            val upstream = repository.upstream()
            repository.branches.unsetUpstream(TRUNK).value()

            current shouldBe TRUNK
            tracking.map { branch -> "${branch.remote}/${branch.name}" } shouldBe listOf(ORIGIN_MAIN)
            upstream shouldBe ORIGIN_MAIN
            repository.upstream() shouldBe null
        }

        test("annotated tags carry a tagger and a message, lightweight tags neither") {
            val repository = twoCommits()
            repository.tags.create(V1, message = "Release one\n\nNotes").value()
            repository.tags.create(LIGHT).value()

            val annotated = repository.tag(V1)
            val lightweight = repository.tag(LIGHT)

            annotated.isAnnotated shouldBe true
            annotated.tagger?.email shouldBe "test@kommit.invalid"
            lightweight.isAnnotated shouldBe false
            lightweight.tagger shouldBe null
            repository.tags.message(V1).value() shouldBe "Release one\n\nNotes"
            repository.tags.message(LIGHT).value() shouldBe null
            repository.tags.message(RefName("none")).isFailed() shouldBe true
        }
    }

    context("remotes") {
        test("tags travel, remotes are listed, renamed, moved and branches deleted") {
            val remote = git.fixture(tempdir().absolutePath, isBare = true)
            val other = git.fixture(tempdir().absolutePath, isBare = true)
            val repository = twoCommits()
            repository.tags.create(V1, message = FIRST).value()
            repository.remotes.add(ORIGIN, RemoteUrl(remote.root)).value()

            repository.remotes.push(ORIGIN, MAIN, tags = TagPush.Annotated).value()
            repository.branches.create(FEATURE).value()
            repository.remotes.push(ORIGIN, FEATURE).value()
            val listed = repository.remoteRefs(ORIGIN)
            repository.remotes.deleteRemoteBranch(ORIGIN, FEATURE).value()
            val remaining = repository.remoteRefs(ORIGIN)
            repository.remotes.setUrl(ORIGIN, RemoteUrl(other.root)).value()
            repository.remotes.rename(from = ORIGIN, to = UPSTREAM).value()
            repository.tags.create(V2).value()
            repository.remotes.pushTag(UPSTREAM, V2).value()
            val renamed = repository.remotes.list().value()

            listed shouldBe listOf("HEAD", "refs/heads/feature", "refs/heads/main", "refs/tags/v1", "refs/tags/v1^{}")
            remaining shouldBe listOf("HEAD", "refs/heads/main", "refs/tags/v1", "refs/tags/v1^{}")
            renamed.single().name shouldBe UPSTREAM
            renamed.single().url shouldBe RemoteUrl(other.root)
            repository.remoteRefs(UPSTREAM) shouldBe listOf("refs/tags/v2")
        }

        test("a shallow fetch without tags brings one commit") {
            val remote = twoCommits()
            val repository = git.fixture(tempdir().absolutePath) {}
            repository.remotes.add(ORIGIN, RemoteUrl("file://${remote.root}")).value()

            repository.remotes.fetch(ORIGIN, tags = TagFetch.None, depth = 1).value()

            val history = repository.history.log { revision = Revision("origin/main") }.value()
            history.size shouldBe 1
        }
    }

    context("history") {
        test("queries, merge bases, ancestry, counts, descriptions and blame") {
            val repository = git.fixture(tempdir().absolutePath) {
                file(path = README, text = ONE)
                commit(FIRST)
                tag(V1.value)
                checkout(FEATURE_NAME, isCreating = true)
                file(path = README, text = ONE + TWO)
                commit(SECOND)
                commit("third")
            }
            val history = repository.history
            val base = repository.resolve(Revision(V1.value)).value()
            val second = repository.resolve(PARENT).value()

            val paged = history.log {
                maxCount = 1
                skip = 1
                paths = listOf(README)
            }
            val ranged = history.log { range(from = Revision(V1.value), to = HEAD) }
            val future = history.log { since = Instant.fromEpochSeconds(FAR_FUTURE) }
            val byAuthor = history.log { author = "Kommit Test" }
            val blamed = history.blame(README).value()

            paged.value().single().subject shouldBe FIRST
            ranged.value().size shouldBe 2
            future.value().isEmpty() shouldBe true
            byAuthor.value().size shouldBe COMMITS
            history.mergeBase(first = MAIN_REVISION, second = HEAD).value() shouldBe base
            history.isAncestor(ancestor = MAIN_REVISION, descendant = HEAD).value() shouldBe true
            history.isAncestor(ancestor = HEAD, descendant = MAIN_REVISION).value() shouldBe false
            history.count(first = HEAD, second = MAIN_REVISION).value() shouldBe AheadBehind(ahead = 2, behind = 0)
            history.describe(HEAD, isUsingLightweightTags = true).value() shouldStartWith "v1-2-g"
            history.describe(HEAD).isFailed() shouldBe true
            blamed.map { line -> line.text } shouldBe listOf("one", "two")
            blamed.map { line -> line.commit } shouldBe listOf(base, second)
        }
    }
})

private suspend fun Repository.entries(): List<StatusEntry> = status().value().entries

private suspend fun Repository.upstream(): String? {
    val listed = branches.list().value()
    return listed.single().upstream
}

private suspend fun Repository.tag(name: RefName): Tag {
    val listed = tags.list().value()
    return listed.single { tag -> tag.name == name }
}

private suspend fun Repository.remoteRefs(remote: RemoteName): List<String> {
    val listed = remotes.listRemote(remote).value()
    return listed.map { ref -> ref.name }
}
