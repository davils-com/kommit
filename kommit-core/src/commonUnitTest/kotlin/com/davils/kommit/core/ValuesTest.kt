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

import com.davils.knot.process.StartFailure
import com.davils.kommit.core.fixture.ADA
import com.davils.kommit.core.fixture.ADA_EMAIL
import com.davils.kommit.core.fixture.ID
import com.davils.kommit.core.fixture.MAIN
import com.davils.kommit.core.fixture.SECRET_URL
import com.davils.kommit.core.fixture.branchState
import com.davils.kommit.core.fixture.entry
import com.davils.kommit.core.fixture.identity
import com.davils.kommit.core.history.Commit
import com.davils.kommit.core.history.FileChange
import com.davils.kommit.core.history.Signature
import com.davils.kommit.core.ref.Branch
import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.ref.PushReport
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.ref.RefUpdate
import com.davils.kommit.core.ref.Remote
import com.davils.kommit.core.ref.RemoteName
import com.davils.kommit.core.ref.RemoteUrl
import com.davils.kommit.core.ref.Tag
import com.davils.kommit.core.ref.UpdateStatus
import com.davils.kommit.core.status.FileState
import com.davils.kommit.core.status.Status
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldNotContain

private const val PATH: String = "a"
private const val OTHER_PATH: String = "b"
private const val SECRET: String = "secret"
private const val UPSTREAM: String = "origin/main"
private const val SUMMARY: String = "x"
private val ORIGIN: RemoteName = RemoteName("origin")

class ValuesTest : FunSpec({
    test("every value equals a copy of itself and differs from another") {
        val update = RefUpdate(source = PATH, destination = PATH, status = UpdateStatus.Rejected, summary = SUMMARY)
        val pairs: List<Pair<Any, Any>> = listOf(
            entry(PATH) to entry(OTHER_PATH),
            branchState(head = ID, branch = MAIN, upstream = UPSTREAM) to branchState(),
            Status(branch = branchState(head = ID), entries = emptyList()) to
                Status(branch = branchState(), entries = emptyList()),
            identity() to identity(name = "Bob"),
            commit(parents = emptyList()) to commit(parents = listOf(ID)),
            change(additions = 1) to change(additions = null),
            Branch(name = MAIN, head = ID, isCurrent = true, upstream = null) to
                Branch(name = MAIN, head = ID, isCurrent = false, upstream = UPSTREAM),
            tag(MAIN) to tag(RefName("v1")),
            Remote(name = ORIGIN, url = RemoteUrl(SECRET_URL)) to Remote(name = RemoteName("up"), url = null),
            update to RefUpdate(source = null, destination = PATH, status = UpdateStatus.Deleted, summary = SUMMARY),
            PushReport(updates = emptyList()) to PushReport(updates = listOf(update)),
            Signature(name = ADA, email = ADA_EMAIL) to Signature(name = ADA, email = "other@example.com"),
        )

        pairs.forEach { [value, other] ->
            value shouldBe value
            value.hashCode() shouldBe value.hashCode()
            value shouldNotBe other
            value shouldNotBe Unit
            isSafeToShow(value.toString()) shouldBe true
        }
    }

    test("values show text from git escaped and never a url") {
        HostileFragments.all.forEach { fragment ->
            val values = listOf(
                entry(fragment),
                identity(name = fragment, email = fragment),
                Branch(name = MAIN, head = ID, isCurrent = false, upstream = fragment),
                change(path = fragment),
            )
            values.forEach { value -> isSafeToShow(value.toString()) shouldBe true }
        }
        val remote = Remote(name = ORIGIN, url = RemoteUrl(SECRET_URL))
        val binary = change(additions = null)

        remote.toString() shouldNotContain SECRET
        commit(message = "one\ntwo").subject shouldBe "one"
        binary.toString() shouldBe "FileChange(\"a\", additions=binary, deletions=binary)"
        branchState().toString() shouldBe "BranchState(head=none, branch=none, upstream=none, ahead=0, behind=0)"
        entry(path = PATH, state = FileState.Untracked).staged shouldBe FileState.Untracked
    }

    test("signatures refuse brackets and control characters") {
        val refused = listOf(
            "" to PATH,
            "a<b" to PATH,
            PATH to "b>",
            "a\n" to PATH,
            "x".repeat(GitLimits.MAX_SIGNATURE_LENGTH + 1) to PATH,
        )

        refused.forEach { [name, email] ->
            val failure = shouldThrow<IllegalArgumentException> { Signature(name = name, email = email) }
            failure.message.orEmpty() shouldNotContain "<"
        }
        Signature(name = ADA, email = ADA_EMAIL).toString() shouldBe """Signature("Ada", "ada@example.com")"""
    }

    test("failures are values that never show their detail") {
        val failures: List<GitFailure> = listOf(
            GitFailure.NotStarted(StartFailure.NotFound),
            GitFailure.UnsupportedVersion(null),
            GitFailure.AuthenticationFailed(SECRET_URL),
            GitFailure.UnknownRevision(SECRET_URL),
            GitFailure.AlreadyExists(SECRET_URL),
            GitFailure.Conflict(SECRET_URL),
            GitFailure.Rejected(listOf(SECRET_URL)),
            GitFailure.Failed(exitCode = 1, detail = SECRET_URL),
            GitFailure.NotARepository,
            GitFailure.TimedOut,
            GitFailure.OutputExceeded,
            GitFailure.NothingToCommit,
            GitFailure.Unreadable,
        )

        failures.forEach { failure ->
            failure.toString() shouldNotContain SECRET
            failure shouldBe failure
            failure.hashCode() shouldBe failure.hashCode()
            failure shouldNotBe Unit
        }
        GitFailure.UnsupportedVersion(null).toString() shouldBe "UnsupportedVersion(unreadable)"
        GitFailure.Failed(exitCode = 1, detail = PATH) shouldNotBe GitFailure.Failed(exitCode = 2, detail = PATH)
        GitFailure.Failed(exitCode = 1, detail = PATH) shouldNotBe GitFailure.Failed(exitCode = 1, detail = OTHER_PATH)
    }
})

private fun commit(parents: List<ObjectId> = emptyList(), message: String = PATH): Commit =
    Commit(id = ID, parents = parents, author = identity(), committer = identity(), message = message)

private fun change(path: String = PATH, additions: Int? = 1): FileChange =
    FileChange(path = path, previousPath = null, additions = additions, deletions = additions)

private fun tag(name: RefName): Tag = Tag(name = name, target = ID, isAnnotated = false, tagger = null)
