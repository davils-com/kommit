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

import com.davils.kommit.core.fixture.isolatedGit
import com.davils.kommit.core.fixture.rawGit
import com.davils.kommit.core.fixture.value
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.ref.RemoteName
import com.davils.kommit.core.ref.RemoteUrl
import com.davils.kommit.core.transfer.TransferPhase
import com.davils.kommit.core.transfer.TransferProgress
import com.davils.kommit.testing.fixture
import com.davils.kore.core.outcome.getOrNull
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.count
import kotlinx.coroutines.flow.first
import java.io.File

private const val README: String = "README.md"
private const val MANY: Int = 3_000
private const val ROUNDS: Int = 3
private const val COMMIT_TIME: Long = 1_700_000_000
private val ORIGIN: RemoteName = RemoteName("origin")
private val MAIN: RefName = RefName("main")

private fun importStream(count: Int): String = buildString {
    for (index in 1..count) {
        val time = COMMIT_TIME + index
        appendLine("commit refs/heads/main")
        appendLine("committer Ada <ada@example.com> $time +0000")
        val message = "commit $index"
        appendLine("data ${message.length}")
        appendLine(message)
        appendLine("M 644 inline file.txt")
        appendLine("data ${index.toString().length}")
        appendLine(index.toString())
    }
}

private fun imported(directory: File, count: Int) {
    rawGit(directory, "fast-import", "--quiet", input = importStream(count))
}

class TransferIntegrationTest : FunSpec({
    val scope = CoroutineScope(Job())
    val git = isolatedGit(scope)
    afterSpec { scope.cancel() }

    suspend fun source(): Repository = git.fixture(tempdir().absolutePath) {
        for (round in 1..ROUNDS) {
            file(path = README, text = "round $round\n")
            commit("round $round")
        }
    }

    test("a clone with a callback reports the progress of the transfer") {
        val origin = source()
        val reported = mutableListOf<TransferProgress>()

        val clone = git.clone(RemoteUrl("file://${origin.root}"), File(tempdir(), "clone").absolutePath) {
            onProgress = { progress -> reported.add(progress) }
        }

        val cloned = clone.value()
        cloned.log().value().size shouldBe ROUNDS
        val phases = reported.map { progress -> progress.phase }
        phases shouldContain TransferPhase.Receiving
        reported.last { progress -> progress.phase == TransferPhase.Receiving }.isComplete shouldBe true
    }

    test("a push and a fetch with a callback report their progress") {
        val bare = git.init(File(tempdir(), "bare.git").absolutePath, isBare = true, initialBranch = MAIN).value()
        val local = source()
        local.remotes.add(ORIGIN, RemoteUrl("file://${bare.root}")).value()
        val pushed = mutableListOf<TransferProgress>()

        local.remotes.push(ORIGIN, MAIN) { progress -> pushed.add(progress) }.value()
        val other = git.clone(RemoteUrl("file://${bare.root}"), File(tempdir(), "other").absolutePath).value()
        git.fixture(other.root) {
            file(path = README, text = "changed\n")
            commit("changed")
        }
        other.remotes.push(ORIGIN, MAIN).value()
        val fetched = mutableListOf<TransferProgress>()
        local.remotes.fetch(ORIGIN) { progress -> fetched.add(progress) }.value()

        pushed.map { progress -> progress.phase } shouldContain TransferPhase.Writing
        fetched.isEmpty() shouldBe false
    }

    test("a stream reads a long history without the output limit and stops early on demand") {
        val directory = tempdir()
        git.init(directory.absolutePath, initialBranch = MAIN).value()
        imported(directory, MANY)
        val limited = isolatedGit(scope) { outputLimit = 1_024 }
        val repository = limited.open(directory.absolutePath).value()

        val everything = repository.history.stream { maxCount = MANY }
        val newest = repository.history.stream { maxCount = MANY }

        everything.count() shouldBe MANY
        newest.first().getOrNull()?.subject shouldBe "commit $MANY"
        repository.log(maxCount = MANY).getOrNull() shouldBe null
    }
})
