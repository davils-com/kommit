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

package com.davils.kommit.core.internal

import com.davils.kommit.core.transfer.TransferPhase
import com.davils.kommit.core.transfer.TransferProgress
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

private const val TOTAL: Long = 12
private const val FIFTEEN: Long = 15

private fun progress(
    phase: TransferPhase,
    done: Long,
    total: Long? = null,
    isRemote: Boolean = false,
    isComplete: Boolean = false,
): TransferProgress = TransferProgress(
    phase = phase,
    done = done,
    total = total,
    isRemote = isRemote,
    isComplete = isComplete,
)

class ProgressParsingTest : FunSpec({
    test("progress lines of git are read") {
        parseProgress("remote: Counting objects:  16% (2/12)        ") shouldBe
            progress(phase = TransferPhase.Counting, done = 2, total = TOTAL, isRemote = true)
        parseProgress("Receiving objects: 100% (12/12), 1.86 KiB | 1.86 MiB/s, done.") shouldBe
            progress(phase = TransferPhase.Receiving, done = TOTAL, total = TOTAL, isComplete = true)
        parseProgress("Enumerating objects: 15, done.") shouldBe
            progress(phase = TransferPhase.Enumerating, done = FIFTEEN, isComplete = true)
    }

    test("other lines are refused") {
        listOf(
            "",
            "Cloning into 'x'...",
            "remote: Total 12 (delta 0), reused 0 (delta 0)",
            "Receiving objects: lots",
            "Receiving objects:  8% (a/12)",
            "Delta compression using up to 16 threads",
        ).forEach { line -> parseProgress(line) shouldBe null }
    }

    test("a progress compares and shows its values") {
        val written = progress(phase = TransferPhase.Writing, done = 1)
        val same = progress(phase = TransferPhase.Writing, done = 1)

        written shouldBe same
        written.hashCode() shouldBe same.hashCode()
        val other = progress(phase = TransferPhase.Writing, done = 2, total = 2, isRemote = true, isComplete = true)
        written shouldNotBe other
        written.toString() shouldBe "TransferProgress(Writing, 1/none, isRemote=false, isComplete=false)"
    }
})
