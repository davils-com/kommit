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
import com.davils.kommit.core.diff.DiffLineKind
import com.davils.kommit.core.diff.FileMode
import com.davils.kommit.core.diff.FilePatch
import com.davils.kommit.core.diff.Whitespace
import com.davils.kommit.core.fixture.isFailed
import com.davils.kommit.core.fixture.isolatedGit
import com.davils.kommit.core.fixture.rawGit
import com.davils.kommit.core.fixture.value
import com.davils.kommit.core.fixture.write
import com.davils.kommit.core.merge.MergeResult
import com.davils.kommit.core.ref.Revision
import com.davils.kommit.testing.FixtureBuilder
import com.davils.kommit.testing.fixture
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.io.bytestring.ByteString
import java.io.File

private const val TEXT: String = "a.txt"
private val isRefusingControlCharactersInNames: Boolean = System.getProperty("os.name").startsWith("Windows")
private val STRANGE: String = "a b ü.txt".takeIf { isRefusingControlCharactersInNames } ?: "a b\tü.txt"
private const val MOVED: String = "moved.txt"
private const val STABLE: String = "stable.txt"
private const val BINARY: String = "data.bin"
private const val LAST: String = "last.txt"
private const val SCRIPT: String = "run.sh"
private val STABLE_TEXT: String = text("a line that stays the same", "and another one", "and a third")
private const val BASE: String = "base"
private const val ONE: String = "one"
private const val THREE: String = "three"
private const val WHOLE: Int = 100
private const val FILES: Int = 4
private val RANGES: List<Int> = listOf(1, 3, 1, 4)
private val ORIGINAL: String = text(ONE, "two", THREE)
private val HEAD: Revision = Revision("HEAD")

private fun markExecutableInIndex(repository: Repository, path: String) {
    rawGit(File(repository.root), "update-index", "--chmod=+x", path)
}

class DiffIntegrationTest : FunSpec({
    val scope = CoroutineScope(Job())
    val git = isolatedGit(scope)
    afterSpec { scope.cancel() }

    suspend fun based(): Repository = git.fixture(tempdir().absolutePath) {
        file(path = TEXT, text = ORIGINAL)
        file(path = STABLE, text = STABLE_TEXT)
        file(path = LAST, text = "x")
        file(path = SCRIPT, text = "echo\n")
        commit(BASE)
    }

    test("a patch reads names, renames, binaries, modes and lines without a line break") {
        val repository = based()
        repository.write(path = TEXT, text = text(ONE, "TWO", THREE, "four"))
        repository.write(path = STRANGE, text = "new\n")
        File(repository.root, STABLE).renameTo(File(repository.root, MOVED))
        File(repository.root, BINARY).writeBytes(byteArrayOf(0, 1, 2))
        repository.write(path = LAST, text = "y")
        repository.addAll().value()
        markExecutableInIndex(repository, SCRIPT)

        val patch = repository.patch { isStaged = true }.value()

        val files = patch.files.associateBy { file -> file.path }
        files.keys shouldBe setOf(TEXT, STRANGE, MOVED, BINARY, LAST, SCRIPT)
        val text = files.getValue(TEXT)
        text.kind shouldBe ChangeKind.Modified
        val hunk = text.hunks.single()
        listOf(hunk.oldStart, hunk.oldCount, hunk.newStart, hunk.newCount) shouldBe RANGES
        hunk.lines.map { line -> line.kind } shouldBe listOf(
            DiffLineKind.Context,
            DiffLineKind.Removed,
            DiffLineKind.Added,
            DiffLineKind.Context,
            DiffLineKind.Added,
        )
        files.getValue(STRANGE).kind shouldBe ChangeKind.Added
        files.getValue(STRANGE).oldId shouldBe null
        renamed(files.getValue(MOVED))
        files.getValue(BINARY).isBinary shouldBe true
        val last = files.getValue(LAST).hunks.single()
        last.lines.map { line -> line.hasNewline } shouldBe listOf(false, false)
        files.getValue(SCRIPT).newMode shouldBe FileMode.Executable
        files.getValue(SCRIPT).hunks.isEmpty() shouldBe true
    }

    test("a patch compares the working tree, revisions, paths and whitespace") {
        val repository = based()
        repository.write(path = TEXT, text = text(ONE, "two  ", THREE))

        val working = repository.patch().value()
        val ignoring = repository.patch { whitespace = Whitespace.IgnoreAtEndOfLine }.value()
        val narrowed = repository.patch { paths = listOf(STABLE) }.value()
        val same = repository.patch {
            from = HEAD
            to = HEAD
        }
        val none = same.value()
        val unknown = repository.patch { from = Revision("nope") }

        working.files.single().newId shouldBe null
        ignoring.files.isEmpty() shouldBe true
        narrowed.files.isEmpty() shouldBe true
        none.files.isEmpty() shouldBe true
        unknown.isFailed() shouldBe true
    }

    test("the changes of a commit include a root commit") {
        val repository = based()

        val root = repository.changes(HEAD, contextLines = 0).value()

        root.files.map { file -> file.kind }.toSet() shouldBe setOf(ChangeKind.Added)
        root.files.size shouldBe FILES
    }

    test("a conflict shows as an unmerged file in the working tree and in the index") {
        val repository = git.fixture(tempdir().absolutePath) {
            file(path = TEXT, text = BASE)
            commit(BASE)
            checkout("feature", isCreating = true)
            file(path = TEXT, text = "theirs")
            commit("theirs")
            checkout("main")
            file(path = TEXT, text = "ours")
            commit("ours")
        }
        repository.merge(Revision("feature")).value() shouldBe MergeResult.Conflicted(listOf(TEXT))

        val working = repository.patch().value()
        val staged = repository.patch { isStaged = true }.value()

        working.files.single().kind shouldBe ChangeKind.Unmerged
        staged.files.single().kind shouldBe ChangeKind.Unmerged
    }

    test("contents are read byte for byte, as text, and checked for existence") {
        val repository = based()
        File(repository.root, BINARY).writeBytes(byteArrayOf(0, -1, 2))
        repository.addAll().value()
        repository.commit(message = "binary", author = FixtureBuilder.SIGNATURE).value()

        val bytes = repository.contents.read(HEAD, BINARY).value()
        val text = repository.contents.readText(HEAD, TEXT).value()

        bytes shouldBe ByteString(0, -1, 2)
        text shouldBe ORIGINAL
        repository.contents.readText(HEAD, BINARY).isFailed() shouldBe true
        repository.contents.read(HEAD, "missing").isFailed() shouldBe true
        repository.contents.exists(HEAD, TEXT).value() shouldBe true
        repository.contents.exists(HEAD, "missing").value() shouldBe false
    }
})

private fun renamed(file: FilePatch) {
    file.kind shouldBe ChangeKind.Renamed
    file.previousPath shouldBe STABLE
    file.similarity shouldBe WHOLE
    file.hunks.isEmpty() shouldBe true
}

private fun text(vararg lines: String): String = lines.joinToString(separator = "\n", postfix = "\n")
