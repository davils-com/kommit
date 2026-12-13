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

import com.davils.knot.testing.TestProcessResults
import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.fixture.GIT
import com.davils.kommit.core.fixture.lines
import com.davils.kommit.core.fixture.repository
import com.davils.kommit.core.fixture.scripted
import com.davils.kore.core.outcome.Outcome
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private const val Z: Char = '\u0000'
private val MESSAGE: String = listOf("Release one", "", "Notes").joinToString(separator = "\n")
private const val FOR_EACH_REF: String = "for-each-ref"
private val SIGNATURE: String = listOf("-----BEGIN PGP SIGNATURE-----", "x", "-----END PGP SIGNATURE-----")
    .joinToString(separator = "\n", postfix = "\n")
private val V1: RefName = RefName("v1")

class TagsTest : FunSpec({
    test("reads the message of an annotated tag without its signature") {
        val output = "tag$Z$SIGNATURE${Z}$MESSAGE\n$SIGNATURE\n"
        val launcher = scripted { on(GIT, FOR_EACH_REF, result = TestProcessResults.exited(output = output)) }

        val message = launcher.repository().tags.message(V1)

        message shouldBe Outcome.Success(MESSAGE)
        launcher.lines().last() shouldBe "for-each-ref --format=%(objecttype)%00%(contents:signature)%00%(contents) " +
            "refs/tags/v1"
    }

    test("a lightweight tag has no message, a missing tag fails and strange output is unreadable") {
        val lightweight = scripted {
            on(GIT, FOR_EACH_REF, result = TestProcessResults.exited(output = "commit$Z${Z}subject\n"))
        }
        val missing = scripted { on(GIT, FOR_EACH_REF, result = TestProcessResults.exited(output = "")) }
        val strange = scripted { on(GIT, FOR_EACH_REF, result = TestProcessResults.exited(output = "tag\n")) }

        lightweight.repository().tags.message(V1) shouldBe Outcome.Success(null)
        missing.repository().tags.message(V1) shouldBe Outcome.Failure(GitFailure.UnknownRevision("no such tag"))
        strange.repository().tags.message(V1) shouldBe Outcome.Failure(GitFailure.Unreadable)
    }
})
