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

package com.davils.kommit.core.ref

import com.davils.kommit.core.ConfigKey
import com.davils.kommit.core.GitLimits
import com.davils.kore.testing.HostileFragments
import com.davils.kore.testing.isSafeToShow
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val LOCAL_URL: String = "/srv/a.git"
private const val SHA1: String = "0123456789abcdef0123456789abcdef01234567"

class ValueTypesTest : FunSpec({
    context("object ids") {
        test("are 40 or 64 lower case hex digits") {
            ObjectId(SHA1).toString() shouldBe SHA1
            ObjectId.isValid("a".repeat(ObjectId.SHA256_LENGTH)) shouldBe true
            listOf("", SHA1.uppercase(), SHA1.drop(1), SHA1 + "0", "g".repeat(ObjectId.SHA1_LENGTH)).forEach { text ->
                ObjectId.isValid(text) shouldBe false
                ObjectId.parseOrNull(text) shouldBe null
            }
            ObjectId.parseOrNull(SHA1) shouldBe ObjectId(SHA1)
        }
    }

    context("ref names") {
        test("follow the rules of check-ref-format") {
            listOf("main", "release/1.0", "feature/x-y_z", "a.b", "v1.0.0", "(detached)").forEach { name ->
                RefName.isValid(name) shouldBe true
                RefName.parseOrNull(name)?.value shouldBe name
            }
        }

        test("refuse what git refuses and what looks like an option") {
            val refused = listOf(
                "", "@", "-main", "/main", "main/", "main.", "a..b", "a@{1}", "a//b", ".hidden", "a/.b", "a.lock",
                "a/b.lock/c", "a b", "a~1", "a^", "a:b", "a?", "a*", "a[", "a\\b", "a\u0000b", "a\u007fb", "a\nb",
                "x".repeat(GitLimits.MAX_NAME_LENGTH + 1),
            )

            refused.forEach { name ->
                RefName.isValid(name) shouldBe false
                RefName.parseOrNull(name) shouldBe null
            }
            RefName.isValid("x".repeat(GitLimits.MAX_NAME_LENGTH)) shouldBe true
        }

        test("remote names also refuse a slash") {
            RemoteName("origin").toString() shouldBe "origin"
            RemoteName.isValid("up/stream") shouldBe false
            RemoteName.parseOrNull("-origin") shouldBe null
            RemoteName.parseOrNull("upstream") shouldBe RemoteName("upstream")
        }
    }

    context("revisions, urls and keys") {
        test("revisions are tokens that never start with a dash") {
            listOf("HEAD", "main~3", "v1.0.0..HEAD", "HEAD^{commit}").forEach { text ->
                Revision(text).value shouldBe text
            }
            listOf("", "-x", "a b", "a\nb", "x".repeat(GitLimits.MAX_REVISION_LENGTH + 1)).forEach { text ->
                Revision.parseOrNull(text) shouldBe null
            }
            Revision.parseOrNull("HEAD") shouldBe Revision("HEAD")
        }

        test("urls refuse the transports that run commands") {
            val accepted = listOf("https://example.com/a.git", "git@example.com:a/b.git", LOCAL_URL, "file:///a")
            accepted.forEach { text -> RemoteUrl(text).toString() shouldBe text }
            listOf("ext::sh -c x", "EXT::x", "fd::3", "-u", "a b", "", "x".repeat(GitLimits.MAX_URL_LENGTH + 1))
                .forEach { text -> RemoteUrl.parseOrNull(text) shouldBe null }
            RemoteUrl.parseOrNull(LOCAL_URL) shouldBe RemoteUrl(LOCAL_URL)
        }

        test("config keys hold an inner dot") {
            listOf("user.email", "branch.main.remote").forEach { text -> ConfigKey(text).toString() shouldBe text }
            listOf("user", ".user", "user.", "-c.x", "a b.c", "").forEach { text ->
                ConfigKey.parseOrNull(text) shouldBe null
            }
            ConfigKey.parseOrNull("user.name") shouldBe ConfigKey("user.name")
        }
    }

    context("messages") {
        test("show a refused value escaped") {
            HostileFragments.all.forEach { fragment ->
                val failure = shouldThrow<IllegalArgumentException> { RefName("-$fragment") }
                isSafeToShow(failure.message.orEmpty()) shouldBe true
            }
            shouldThrow<IllegalArgumentException> { ObjectId("x") }
            shouldThrow<IllegalArgumentException> { RemoteName("a/b") }
            shouldThrow<IllegalArgumentException> { Revision("-x") }
            shouldThrow<IllegalArgumentException> { RemoteUrl("ext::x") }
            shouldThrow<IllegalArgumentException> { ConfigKey("x") }
        }
    }
})
