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

import com.davils.kommit.core.diff.ChangeKind
import com.davils.kommit.core.diff.DiffLineKind
import com.davils.kommit.core.diff.FileMode
import com.davils.kommit.core.ref.ObjectId
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe

private const val Z: Char = '\u0000'
private const val N: Char = '\n'
private const val OLD: String = "1111111111111111111111111111111111111111"
private const val NEW: String = "2222222222222222222222222222222222222222"
private const val ZERO: String = "0000000000000000000000000000000000000000"
private const val REGULAR: String = "100644"
private const val MODIFIED: String = ":$REGULAR $REGULAR $OLD $NEW M"
private const val ONE_LINE: String = "@@ -1 +1 @@"
private const val WHOLE: Int = 100
private const val GIT_HEADER: String = "diff --git a/a b/a"

private fun raw(vararg records: String): String = records.joinToString(separator = "") { record -> "$record$Z" }

private fun lines(vararg lines: String): String = lines.joinToString(separator = "$N", postfix = "$N")

class PatchParsingTest : FunSpec({
    test("reads raw records and their patches in order") {
        val records = raw(
            MODIFIED,
            "a",
            ":$REGULAR $REGULAR $OLD $OLD R100",
            "old name",
            "new\tname",
            ":000000 100755 $ZERO $NEW A",
            "b",
            "::$REGULAR $REGULAR $REGULAR $OLD $NEW $ZERO MM",
            "c",
            ":$REGULAR 000000 $OLD $ZERO U",
            "d",
        )
        val patch = lines(
            GIT_HEADER,
            "index 1..2 100644",
            "--- a/a",
            "+++ b/a",
            "@@ -1,3 +1,3 @@ fun main",
            " same",
            "-old",
            "\\ No newline at end of file",
            "+new",
            "",
            "@@ -9 +9 @@",
            "-x",
            "+y",
            "diff --git a/old b/new",
            "similarity index 100%",
            "diff --git a/b b/b",
            "new file mode 100755",
            "Binary files /dev/null and b/b differ",
            "* Unmerged path d",
        )
        val output = records + Z + patch

        val files = parsePatch(output).shouldNotBeNull().files

        files.map { file -> file.kind } shouldBe listOf(
            ChangeKind.Modified,
            ChangeKind.Renamed,
            ChangeKind.Added,
            ChangeKind.Unmerged,
            ChangeKind.Unmerged,
        )
        val modified = files[0]
        modified.hunks.size shouldBe 2
        modified.hunks[0].section shouldBe "fun main"
        modified.hunks[0].lines.map { line -> line.kind to line.hasNewline } shouldBe listOf(
            DiffLineKind.Context to true,
            DiffLineKind.Removed to false,
            DiffLineKind.Added to true,
            DiffLineKind.Context to true,
        )
        modified.hunks[1].oldCount shouldBe 1
        files[1].previousPath shouldBe "old name"
        files[1].path shouldBe "new\tname"
        files[1].similarity shouldBe WHOLE
        files[2].oldMode shouldBe null
        files[2].newMode shouldBe FileMode.Executable
        files[2].isBinary shouldBe true
        val [combined, unmerged] = files.takeLast(2)
        combined.newId shouldBe null
        combined.oldId shouldBe null
        unmerged.oldId shouldBe ObjectId(OLD)
    }

    test("an empty diff is an empty patch") {
        parsePatch("").shouldNotBeNull().files shouldBe emptyList()
    }

    test("refuses output it cannot read") {
        val modified = raw(MODIFIED, "a") + Z
        val refused = listOf(
            raw("$REGULAR $REGULAR $OLD $NEW M", "a"),
            raw(":$REGULAR $REGULAR $OLD $NEW", "a"),
            raw(":$REGULAR $REGULAR $OLD $NEW Q", "a"),
            raw(":999999 $REGULAR $OLD $NEW M", "a"),
            raw(":$REGULAR $REGULAR nope $NEW M", "a"),
            raw(":$REGULAR $REGULAR $OLD $NEW R200", "a", "b"),
            raw(":$REGULAR $REGULAR $OLD $NEW R100", "a"),
            raw(":$REGULAR $REGULAR $OLD $NEW M", ""),
            modified + lines("garbage", GIT_HEADER),
            modified,
            modified + lines(GIT_HEADER, GIT_HEADER),
            modified + lines("* Unmerged path a"),
            modified + lines(GIT_HEADER, ONE_LINE, "-a"),
            modified + lines(GIT_HEADER, ONE_LINE, "-a", "-b"),
            modified + lines(GIT_HEADER, ONE_LINE, "?a", "+b"),
            modified + lines(GIT_HEADER, "@@ nonsense @@"),
            modified + lines(GIT_HEADER, "@@ -1,x +1 @@"),
            modified + lines(GIT_HEADER, "@@ -1 1 @@"),
            modified + lines(GIT_HEADER, "@@ -1 +1"),
            modified + lines(GIT_HEADER, "@@ -1,1,1 +1 @@"),
            modified + lines(GIT_HEADER, "@@ --1 +1 @@"),
        )

        refused.forEach { output -> parsePatch(output) shouldBe null }
    }
})
