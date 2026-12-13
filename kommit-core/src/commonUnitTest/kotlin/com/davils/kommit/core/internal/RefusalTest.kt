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

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val ID: String = "1111111111111111111111111111111111111111"
private const val OTHER: String = "2222222222222222222222222222222222222222"
private const val Z: Char = '\u0000'
private const val U: Char = '\u001f'
private const val HEAD: String = "# branch.oid $ID$Z# branch.head main$Z"
private const val MODES: String = "N... 100644 100644 100644 $ID $ID"
private const val IDENTITY: String = "Ada${U}ada@example.com${U}1 +0000"

private const val LINE: String = "\tline"
private const val HEADER: String = "$ID 1 1 1"
private const val AUTHOR: String = "author Ada"
private const val MAIL: String = "author-mail <ada@example.com>"
private const val TIME: String = "author-time 1"
private const val PAIR: String = ":100644 100644 $ID $OTHER "
private const val SIMILARITY: Int = 90

private fun blame(vararg lines: String): String = lines.joinToString(separator = "\n", postfix = "\n")

private fun described(vararg fields: String): String = blame(HEADER, *fields, "filename a.txt", LINE)

class RefusalTest : FunSpec({
    test("blame refuses headers and descriptions it cannot read") {
        listOf(
            blame("nonsense 1 1", LINE),
            blame("$ID x 1", LINE),
            blame("$ID 1 x", LINE),
            blame("$ID 1", LINE),
            blame("$HEADER 1 1", LINE),
            blame(HEADER, AUTHOR, MAIL, TIME, LINE),
            described(MAIL, TIME),
            described(AUTHOR, TIME),
            described(AUTHOR, MAIL, "author-time soon"),
            blame(HEADER, AUTHOR),
        ).forEach { output -> parseBlame(output) shouldBe null }
    }

    test("raw records refuse scores, statuses and modes they cannot read") {
        listOf(
            PAIR + "R101${Z}a${Z}b$Z",
            PAIR + "X${Z}a$Z",
            ":100644 777777 $ID $OTHER M${Z}a$Z",
            ":100644 100644 nonsense $OTHER M${Z}a$Z",
            PAIR + "R${Z}a$Z",
            "100644 100644 $ID $OTHER M${Z}a$Z",
        ).forEach { raw -> parseRawRecords(raw) shouldBe null }
        val records = parseRawRecords(PAIR + "R090${Z}a${Z}b$Z").orEmpty()
        records.single().similarity shouldBe SIMILARITY
    }

    test("hunk headers refuse ranges they cannot read") {
        listOf(
            "@@ -1 @@",
            "@@ -1,2 1,2 @@",
            "@@ -x +1 @@",
            "@@ -1,2,3 +1 @@",
            "@@ --1 +1 @@",
            "@@ -1 +1,-2 @@",
            "@@ -1 +1",
            "-1 +1 @@",
        ).forEach { line -> hunkHeaderOf(line) shouldBe null }
    }

    test("stash records refuse fields they cannot read") {
        parseStashCommit("$ID$U$OTHER$U$IDENTITY$U$IDENTITY") shouldBe null
        parseStashCommit("nonsense$U$ID $OTHER$U$IDENTITY$U$IDENTITY") shouldBe null
        parseStashCommit("$ID$U$ID $OTHER$U$IDENTITY") shouldBe null
        parseStashes("$ID$Z") shouldBe null
        parseStashes("nonsense${U}a$Z") shouldBe null
    }

    test("status entries refuse states and conflicts they cannot read") {
        listOf(
            "1 X. $MODES a.kt$Z",
            "1 .X $MODES a.kt$Z",
            "1 . $MODES a.kt$Z",
            "u XY N... 100644 100644 100644 100644 $ID $ID $ID both.kt$Z",
            "u UU N... 100644 100644 100644 100644 $ID $ID$Z",
        ).forEach { record -> parseStatus(HEAD + record) shouldBe null }
    }
})
