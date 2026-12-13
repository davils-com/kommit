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
private const val MERGE: String = "merge"
private const val STATUS: String = "status"
private const val COMMIT: String = "commit"

class ClassificationTest : FunSpec({
    test("tells the failures of git apart by what git says") {
        val cases = mapOf(
            "fatal: not a git repository (or any of the parent directories): .git" to GitFailure.NotARepository::class,
            "fatal: Authentication failed for 'https://example.com/'" to GitFailure.AuthenticationFailed::class,
            "fatal: could not read Username for 'https://example.com': terminal prompts disabled" to
                GitFailure.AuthenticationFailed::class,
            "Host key verification failed." to GitFailure.AuthenticationFailed::class,
            "fatal: a branch named 'main' already exists" to GitFailure.AlreadyExists::class,
            "error: Your local changes to the following files would be overwritten by checkout:" to
                GitFailure.Conflict::class,
            "fatal: Not possible to fast-forward, aborting." to GitFailure.Conflict::class,
            "fatal: ambiguous argument 'nope': unknown revision or path not in the working tree." to
                GitFailure.UnknownRevision::class,
            "error: pathspec 'x' did not match any file(s) known to git" to GitFailure.UnknownRevision::class,
            "fatal: repository 'https://example.com/a.git/' not found" to GitFailure.UnknownRevision::class,
            "fatal: something else" to GitFailure.Failed::class,
        )

        cases.forEach { [error, type] ->
            val failure = classify(GitOutput(exitCode = FATAL, output = "", error = error), MERGE)
            failure::class shouldBe type
        }
    }

    test("never reads names, paths or the output of a command") {
        val quoted = "error: pathspec 'authentication failed' did not match any file(s) known to git"
        val listed = """
            |error: The following untracked files would be removed:
            |${"\t"}already exists
        """.trimMargin()
        val written = GitOutput(exitCode = 1, output = "conflict.txt | 2 +-\nauthentication failed\n", error = "")

        classify(GitOutput(exitCode = 1, output = "", error = quoted), STATUS)
            .shouldBeInstanceOf<GitFailure.UnknownRevision>()
        classify(GitOutput(exitCode = 1, output = "", error = listed), STATUS).shouldBeInstanceOf<GitFailure.Failed>()
        classify(written, MERGE).shouldBeInstanceOf<GitFailure.Failed>()
    }

    test("a conflict or an empty commit belongs to the commands that report it") {
        val conflict = GitOutput(exitCode = 1, output = "CONFLICT (content): Merge conflict in a.txt\n", error = "")
        val nothing = GitOutput(exitCode = 1, output = "nothing to commit, working tree clean", error = "")

        classify(conflict, MERGE).shouldBeInstanceOf<GitFailure.Conflict>()
        classify(conflict, STATUS).shouldBeInstanceOf<GitFailure.Failed>()
        classify(nothing, COMMIT) shouldBe GitFailure.NothingToCommit
        classify(nothing, MERGE).shouldBeInstanceOf<GitFailure.Failed>()
    }

    test("cuts the detail and keeps the exit code") {
        val long = GitOutput(exitCode = 2, output = "", error = "x".repeat(GitLimits.MAX_DETAIL_LENGTH * 2))

        val failure = classify(long, STATUS).shouldBeInstanceOf<GitFailure.Failed>()

        failure.detail.length shouldBe GitLimits.MAX_DETAIL_LENGTH
        failure.exitCode shouldBe 2
    }
})
