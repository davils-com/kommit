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

package com.davils.kommit.core.transfer

import com.davils.knot.testing.TestProcessResults
import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.fixture.GIT
import com.davils.kommit.core.fixture.RecordingLogger
import com.davils.kommit.core.fixture.lines
import com.davils.kommit.core.fixture.repository
import com.davils.kommit.core.fixture.scripted
import com.davils.kommit.core.git
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.ref.RemoteName
import com.davils.kommit.core.ref.RemoteUrl
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.kheck.LogLevel
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain

private const val URL: String = "https://example.com/a.git"
private const val TARGET: String = "/clone"
private const val FETCH: String = "fetch"
private const val CLONE: String = "clone"
private const val ORIGIN: String = "origin"
private const val PROGRESS_FAILED: String = "A progress callback of the application failed"
private const val TOTAL: Long = 4
private val PROGRESS: String = listOf(
    "remote: Counting objects:  50% (2/4)        \rremote: Counting objects: 100% (4/4), done.        \n",
    "Receiving objects: 100% (4/4), done.\n",
).joinToString(separator = "")

class TransferTest : FunSpec({
    test("a fetch with a callback reports the progress of git") {
        val launcher = scripted { on(GIT, FETCH, result = TestProcessResults.exited(error = PROGRESS)) }
        val reported = mutableListOf<TransferProgress>()

        val fetched = launcher.repository().remotes.fetch(RemoteName(ORIGIN)) { progress -> reported.add(progress) }

        fetched shouldBe Outcome.Success(Unit)
        reported.map { progress -> progress.phase } shouldBe
            listOf(TransferPhase.Counting, TransferPhase.Counting, TransferPhase.Receiving)
        reported.last() shouldBe
            TransferProgress(
                phase = TransferPhase.Receiving,
                done = TOTAL,
                total = TOTAL,
                isRemote = false,
                isComplete = true,
            )
        launcher.lines() shouldContain "fetch --progress --end-of-options origin"
    }

    test("a callback that throws is contained and logged once, and the transfer goes on") {
        val logger = RecordingLogger()
        val launcher = scripted { on(GIT, FETCH, result = TestProcessResults.exited(error = PROGRESS)) }
        val repository = launcher.repository { logging { this.logger = logger } }

        val fetched = repository.remotes.fetch(RemoteName(ORIGIN)) { error("callback") }

        fetched shouldBe Outcome.Success(Unit)
        val record = logger.single(PROGRESS_FAILED)
        record.level shouldBe LogLevel.Warn
        record.text("kommit.git.command") shouldBe FETCH
    }

    test("a failed transfer with a callback is classified as without one") {
        val error = "fatal: Authentication failed for 'x'\n"
        val launcher = scripted { on(GIT, FETCH, result = TestProcessResults.exited(exitCode = 128, error = error)) }

        val fetched = launcher.repository().remotes.fetch(RemoteName(ORIGIN)) { }

        (fetched as Outcome.Failure).failure::class shouldBe GitFailure.AuthenticationFailed::class
    }

    test("a transfer that times out with a callback fails") {
        val launcher = scripted { on(GIT, FETCH, result = TestProcessResults.timedOut()) }

        launcher.repository().remotes.fetch(RemoteName(ORIGIN)) { } shouldBe Outcome.Failure(GitFailure.TimedOut)
    }

    test("clone options build the command line") {
        val launcher = scripted()
        val reported = mutableListOf<TransferProgress>()

        git(launcher).clone(RemoteUrl(URL), TARGET) {
            branch = RefName("dev")
            depth = 1
            isBare = true
            isSingleBranch = true
            filter = CloneFilter.Blobless
            isRecursingSubmodules = true
            onProgress = { progress -> reported.add(progress) }
        }
        git(launcher).clone(RemoteUrl(URL), TARGET) { filter = CloneFilter.Treeless }

        launcher.lines().filter { line -> line.startsWith(CLONE) } shouldBe listOf(
            "clone --progress --bare --branch=dev --depth=1 --single-branch --filter=blob:none --recurse-submodules " +
                "-- $URL $TARGET",
            "clone --quiet --no-single-branch --filter=tree:0 -- $URL $TARGET",
        )
    }

    test("clone options show their values but never the callback") {
        val builder = CloneOptionsBuilder()
        builder.onProgress = { }
        val options = builder.build()

        options.toString() shouldBe "CloneOptions(branch=none, depth=none, isBare=false, isSingleBranch=false, " +
            "filter=none, isRecursingSubmodules=false)"
        options.toString() shouldNotContain "Function"
        builder.toString() shouldBe "CloneOptionsBuilder"
    }
})
