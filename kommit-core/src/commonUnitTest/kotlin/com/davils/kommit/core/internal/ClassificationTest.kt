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

import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.GitLimits
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf

private const val FATAL: Int = 128

class ClassificationTest : FunSpec({
    test("tells the failures of git apart by what git says") {
        val cases = mapOf(
            "fatal: not a git repository (or any of the parent directories): .git" to GitFailure.NotARepository::class,
            "fatal: Authentication failed for 'https://example.com/'" to GitFailure.AuthenticationFailed::class,
            "fatal: could not read Username for 'https://example.com': terminal prompts disabled" to
                GitFailure.AuthenticationFailed::class,
            "fatal: a branch named 'main' already exists" to GitFailure.AlreadyExists::class,
            "error: Your local changes to the following files would be overwritten by checkout" to
                GitFailure.Conflict::class,
            "fatal: Not possible to fast-forward, aborting." to GitFailure.Conflict::class,
            "fatal: ambiguous argument 'nope': unknown revision or path not in the working tree." to
                GitFailure.UnknownRevision::class,
            "error: pathspec 'x' did not match any file(s) known to git" to GitFailure.UnknownRevision::class,
            "fatal: something else" to GitFailure.Failed::class,
        )

        cases.forEach { (error, type) ->
            val failure = classify(GitOutput(exitCode = FATAL, output = "", error = error))
            failure::class shouldBe type
        }
    }

    test("reads the standard output too and cuts the detail") {
        val nothing = classify(GitOutput(exitCode = 1, output = "nothing to commit, working tree clean", error = ""))
        val long = classify(GitOutput(exitCode = 2, output = "", error = "x".repeat(GitLimits.MAX_DETAIL_LENGTH * 2)))

        nothing shouldBe GitFailure.NothingToCommit
        long.shouldBeInstanceOf<GitFailure.Failed>().detail.length shouldBe GitLimits.MAX_DETAIL_LENGTH
        long.exitCode shouldBe 2
    }
})
