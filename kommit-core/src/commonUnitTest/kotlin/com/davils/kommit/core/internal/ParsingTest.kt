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

import com.davils.kommit.core.fixture.CURRENT_VERSION
import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.ref.RemoteUrl
import com.davils.kommit.core.ref.UpdateStatus
import com.davils.kommit.core.status.FileState
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlin.time.Instant

private const val A: String = "1111111111111111111111111111111111111111"
private const val B: String = "2222222222222222222222222222222222222222"
private const val MODES: String = "N... 100644 100644 100644 $A $B"
private const val U: Char = UNIT_SEPARATOR
private const val Z: Char = NUL
private const val TAB: Char = '\t'
private const val OLD: String = "old.kt"
private const val ADA: String = "Ada"
private const val ADA_EMAIL: String = "ada@example.com"
private const val AUTHORED: String = "10"
private const val ADDED: Int = 3

class ParsingTest : FunSpec({
    context("status") {
        test("reads the branch and every kind of entry") {
            val output = listOf(
                "# branch.oid $A",
                "# branch.head main",
                "# branch.upstream origin/main",
                "# branch.ab +2 -1",
                "1 .M $MODES src/a b.kt",
                "2 R. $MODES R100 new.kt",
                OLD,
                "u UU N... 100644 100644 100644 100644 $A $B $A both.kt",
                "? notes.txt",
                "",
            ).joinToString(Z.toString())

            val status = parseStatus(output).shouldNotBeNull()

            status.branch.head shouldBe ObjectId(A)
            status.branch.branch shouldBe RefName("main")
            status.branch.upstream shouldBe "origin/main"
            status.branch.ahead shouldBe 2
            status.branch.behind shouldBe 1
            status.entries.map { entry -> entry.path } shouldBe listOf("src/a b.kt", "new.kt", "both.kt", "notes.txt")
            status.entries[0].unstaged shouldBe FileState.Modified
            status.entries[0].staged shouldBe FileState.Unmodified
            status.entries[1].previousPath shouldBe OLD
            status.entries[1].staged shouldBe FileState.Renamed
            status.entries[2].staged shouldBe FileState.Unmerged
            status.entries.last().staged shouldBe FileState.Untracked
            status.isClean shouldBe false
        }

        test("reads a fresh repository and a detached head") {
            val fresh = parseStatus("# branch.oid (initial)$Z# branch.head main$Z").shouldNotBeNull()
            val detached = parseStatus("# branch.oid $A$Z# branch.head (detached)$Z").shouldNotBeNull()

            fresh.branch.head shouldBe null
            fresh.isClean shouldBe true
            fresh.branch.upstream shouldBe null
            fresh.branch.ahead shouldBe 0
            detached.branch.branch shouldBe null
        }

        test("refuses output it cannot read") {
            val head = "# branch.oid $A$Z# branch.head main$Z"
            listOf(
                "",
                "# branch.head main$Z",
                "# branch.oid $A$Z",
                head + "x broken$Z",
                head + "1 .M short$Z",
                head + "1 .X $MODES a$Z",
                head + "1 .MM $MODES a$Z",
                head + "1$Z",
                head + "1 M$Z",
                "# branch.oid $A$Z# branch.head -x$Z" + "1 .X $MODES a$Z",
            ).forEach { output -> parseStatus(output) shouldBe null }
        }
    }

    context("log") {
        test("reads commits with parents, identities and messages") {
            val message = listOf("subject", "", "body", "").joinToString(NEWLINE.toString())
            val first = listOf(A, B, ADA, ADA_EMAIL, AUTHORED, "Bob", "bob@example.com", "20", message)
            val root = listOf(B, "", ADA, ADA_EMAIL, "5", ADA, ADA_EMAIL, "5", "root\n")
            val output = first.joinToString(U.toString()) + Z + "\n" + root.joinToString(U.toString()) + Z

            val commits = parseLog(output).shouldNotBeNull()

            commits.size shouldBe 2
            commits[0].id shouldBe ObjectId(A)
            commits[0].parents shouldBe listOf(ObjectId(B))
            commits[0].author.name shouldBe "Ada"
            commits[0].author.at shouldBe Instant.fromEpochSeconds(AUTHORED.toLong())
            commits[0].committer.email shouldBe "bob@example.com"
            commits[0].message shouldBe "subject\n\nbody"
            commits[0].subject shouldBe "subject"
            commits[1].parents.shouldBeEmpty()
            parseLog("") shouldBe emptyList()
        }

        test("refuses a commit it cannot read") {
            val fields = listOf(A, B, "n", "e", "1", "n", "e", "1", "m")
            val author = 4
            val committer = 7
            listOf(
                fields.take(author + 1),
                fields.take(1),
                fields.toMutableList().also { list -> list[0] = "bad" },
                fields.toMutableList().also { list -> list[1] = "bad" },
                fields.toMutableList().also { list -> list[author] = "soon" },
                fields.toMutableList().also { list -> list[committer] = "late" },
            ).forEach { broken -> parseLog(broken.joinToString(U.toString()) + Z) shouldBe null }
        }
    }

    context("numstat") {
        test("reads changes, renames and binary files") {
            val changed = "$ADDED${TAB}1${TAB}src/a.kt$Z"
            val renamed = "0${TAB}0$TAB$Z$OLD${Z}new.kt$Z"
            val output = changed + renamed + "-$TAB-${TAB}image.png$Z"

            val changes = parseNumstat(output).shouldNotBeNull()

            changes.map { change -> change.path } shouldBe listOf("src/a.kt", "new.kt", "image.png")
            changes[0].additions shouldBe ADDED
            changes[0].deletions shouldBe 1
            changes[1].previousPath shouldBe OLD
            changes[2].isBinary shouldBe true
            changes[0].isBinary shouldBe false
            parseNumstat("") shouldBe emptyList()
        }

        test("refuses lines it cannot read") {
            val refused = listOf(
                "x${TAB}1${TAB}a$Z",
                "1${TAB}1$Z",
                "1${TAB}1$TAB${Z}old$Z",
                "-${TAB}1${TAB}a$Z",
                "1${TAB}1$TAB${Z}old",
            )
            refused.forEach { output ->
                parseNumstat(output) shouldBe null
            }
        }
    }

    context("refs") {
        test("reads branches, tags and remotes") {
            val branches = parseBranches("refs/heads/main$Z$A$Z*${Z}origin/main\nrefs/heads/dev$Z$B$Z $Z\n")
                .shouldNotBeNull()
            val tags = parseTags(
                "refs/tags/v1$Z$A$Z${Z}commit$Z$Z$Z\nrefs/tags/v2$Z$B$Z$A${Z}tag${Z}Ada${Z}ada@example.com${Z}5\n",
            ).shouldNotBeNull()
            val remotes = parseRemotes("remote.origin.url\nhttps://e.com/a.git${Z}remote.bad/name.url\nx$Z")

            branches.map { branch -> branch.isCurrent } shouldBe listOf(true, false)
            branches[0].upstream shouldBe "origin/main"
            branches[1].upstream shouldBe null
            tags.map { tag -> tag.target } shouldBe listOf(ObjectId(A), ObjectId(A))
            tags.map { tag -> tag.isAnnotated } shouldBe listOf(false, true)
            tags[0].tagger shouldBe null
            tags[1].tagger?.name shouldBe "Ada"
            remotes.single().url shouldBe RemoteUrl("https://e.com/a.git")
        }

        test("refuse refs they cannot read") {
            val branches = listOf(
                "refs/heads/-x$Z$A$Z $Z",
                "refs/heads/x${Z}bad$Z $Z",
                "refs/heads/x$Z$A",
                "refs/heads/x",
            )
            branches.forEach { line ->
                parseBranches(line) shouldBe null
            }
            val tags = listOf(
                "refs/tags/-x$Z$A$Z${Z}commit$Z$Z$Z",
                "refs/tags/x${Z}bad$Z${Z}commit$Z$Z$Z",
                "refs/tags/x$Z$A$Z${Z}tag${Z}Ada${Z}ada@example.com${Z}never",
                "refs/tags/x$Z$A",
            )
            tags.forEach { line ->
                parseTags(line) shouldBe null
            }
        }
    }

    context("push and version") {
        test("reads every kind of ref update") {
            val output = listOf(
                "To /srv/a.git",
                " ${TAB}refs/heads/a:refs/heads/a${TAB}abc..def",
                "+${TAB}refs/heads/b:refs/heads/b${TAB}abc...def (forced update)",
                "-$TAB:refs/heads/c$TAB[deleted]",
                "*${TAB}refs/heads/d:refs/heads/d$TAB[new branch]",
                "!${TAB}refs/heads/e:refs/heads/e$TAB[rejected] (non-fast-forward)",
                "=${TAB}refs/heads/f:refs/heads/f$TAB[up to date]",
                "?${TAB}x:y${TAB}z",
                "ab${TAB}x:y${TAB}z",
                "Done",
            ).joinToString(NEWLINE.toString())

            val report = parsePush(output)

            report.updates.map { update -> update.status } shouldBe UpdateStatus.entries
            report.updates[2].source shouldBe null
            report.rejected.single().destination shouldBe "refs/heads/e"
        }

        test("reads versions with vendor suffixes and refuses others") {
            parseVersion("git version 2.47.1\n") shouldBe CURRENT_VERSION
            parseVersion("git version 2.47.1 (Apple Git-146)") shouldBe CURRENT_VERSION
            parseVersion("git version 2.47.1.windows.1") shouldBe CURRENT_VERSION
            listOf("git version 2.47", "hello", "git version x2.1.1").forEach { text ->
                parseVersion(text) shouldBe null
            }
        }
    }
})
