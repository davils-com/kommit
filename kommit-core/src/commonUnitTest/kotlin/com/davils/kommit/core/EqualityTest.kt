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

import com.davils.kommit.core.diff.ChangeKind
import com.davils.kommit.core.diff.DiffLine
import com.davils.kommit.core.diff.DiffLineKind
import com.davils.kommit.core.diff.FileMode
import com.davils.kommit.core.diff.FilePatch
import com.davils.kommit.core.diff.Hunk
import com.davils.kommit.core.diff.Patch
import com.davils.kommit.core.fixture.ID
import com.davils.kommit.core.fixture.MAIN
import com.davils.kommit.core.fixture.branchState
import com.davils.kommit.core.fixture.entry
import com.davils.kommit.core.fixture.identity
import com.davils.kommit.core.history.AheadBehind
import com.davils.kommit.core.history.BlameLine
import com.davils.kommit.core.log.GitLogging
import com.davils.kommit.core.merge.MergeResult
import com.davils.kommit.core.metrics.GitMetrics
import com.davils.kommit.core.ref.RemoteBranch
import com.davils.kommit.core.ref.RemoteName
import com.davils.kommit.core.ref.RemoteRef
import com.davils.kommit.core.ref.Tag
import com.davils.kommit.core.stash.StashEntry
import com.davils.kommit.core.stash.StashIndex
import com.davils.kommit.core.status.ConflictKind
import com.davils.kommit.core.status.FileState
import com.davils.kommit.core.status.Status
import com.davils.kommit.core.status.StatusEntry
import com.davils.kommit.core.submodule.Submodule
import com.davils.kommit.core.submodule.SubmoduleState
import com.davils.kommit.core.transfer.TransferPhase
import com.davils.kommit.core.transfer.TransferProgress
import com.davils.kommit.core.worktree.Worktree
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

private const val PATH: String = "a.txt"
private const val FOREIGN: String = "foreign"

private val line: DiffLine = DiffLine(kind = DiffLineKind.Added, text = "x", hasNewline = true)
private val hunk: Hunk = Hunk(
    oldStart = 1,
    oldCount = 0,
    newStart = 1,
    newCount = 1,
    section = "",
    lines = listOf(line),
)
private val renamed: FilePatch = FilePatch(
    path = PATH,
    previousPath = "old.txt",
    kind = ChangeKind.Renamed,
    similarity = 90,
    oldMode = FileMode.Regular,
    newMode = FileMode.Regular,
    oldId = ID,
    newId = ID,
    isBinary = false,
    hunks = listOf(hunk),
)

private val values: List<Any> = listOf(
    line,
    hunk,
    renamed,
    Patch(listOf(renamed)),
    Submodule(path = PATH, commit = ID, state = SubmoduleState.Current),
    Worktree(path = PATH, head = ID, branch = MAIN, isBare = false, isLocked = false, isPrunable = false),
    TransferProgress(phase = TransferPhase.Writing, done = 1, total = 1, isRemote = false, isComplete = true),
    StashEntry(index = StashIndex.NEWEST, id = ID, message = FOREIGN),
    Tag(name = MAIN, target = ID, isAnnotated = true, tagger = identity()),
    RemoteRef(name = "refs/heads/main", id = ID),
    RemoteBranch(remote = RemoteName("origin"), name = MAIN, head = ID),
    BlameLine(line = 1, commit = ID, originalLine = 1, originalPath = PATH, author = identity(), text = FOREIGN),
    AheadBehind(ahead = 1, behind = 2),
    GitMetrics.None,
    GitLogging.None,
    Status(branch = branchState(), entries = listOf(entry(PATH))),
    entry(PATH),
    MergeResult.Merged(ID),
    MergeResult.FastForwarded(ID),
    MergeResult.Conflicted(listOf(PATH)),
)

class EqualityTest : FunSpec({
    test("a value never equals a value of another type") {
        values.forEach { value -> value shouldNotBe FOREIGN }
    }

    test("optional parts show in the text of a value") {
        val conflicted = StatusEntry(
            path = PATH,
            previousPath = null,
            staged = FileState.Modified,
            unstaged = FileState.Modified,
            conflict = ConflictKind.BothModified,
        )

        conflicted.toString() shouldBe
            "StatusEntry(\"$PATH\", staged=Modified, unstaged=Modified, conflict=BothModified)"
        renamed.toString().contains("\"old.txt\"") shouldBe true
    }
})
