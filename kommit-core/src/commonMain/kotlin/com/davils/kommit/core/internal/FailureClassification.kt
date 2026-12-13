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

private val notARepository: List<String> = listOf("not a git repository")
private val authentication: List<String> = listOf(
    "authentication failed",
    "could not read username",
    "could not read password",
    "terminal prompts disabled",
    "permission denied (publickey",
    "invalid username or password",
)
private val nothingToCommit: List<String> = listOf("nothing to commit", "no changes added to commit")
private val unknown: List<String> = listOf(
    "unknown revision",
    "bad revision",
    "did not match any",
    "invalid reference",
    "not a valid object name",
    "not a valid ref",
    "couldn't find remote ref",
    "no such remote",
    "no such ref",
    "does not have any commits yet",
    "not found: did you run git update-server-info",
    "does not appear to be a git repository",
    "repository not found",
    "' not found",
    "' does not exist",
)
private val exists: List<String> = listOf("already exists")
private val conflict: List<String> = listOf(
    "conflict",
    "would be overwritten",
    "not possible to fast-forward",
    "divergent branches",
    "you have unmerged paths",
    "needs merge",
    "cannot pull with rebase",
    "is not fully merged",
)

internal fun classify(output: GitOutput): GitFailure {
    val text = (output.error + "\n" + output.output).lowercase()
    val detail = output.error.take(GitLimits.MAX_DETAIL_LENGTH)
    val rules: List<Pair<List<String>, () -> GitFailure>> = listOf(
        notARepository to { GitFailure.NotARepository },
        authentication to { GitFailure.AuthenticationFailed(detail) },
        nothingToCommit to { GitFailure.NothingToCommit },
        exists to { GitFailure.AlreadyExists(detail) },
        conflict to { GitFailure.Conflict(detail) },
        unknown to { GitFailure.UnknownRevision(detail) },
    )
    val failed = GitFailure.Failed(exitCode = output.exitCode, detail = detail)
    val rule = rules.firstOrNull { [phrases, _] -> text.mentions(phrases) } ?: return failed
    return rule.second()
}

private fun String.mentions(phrases: List<String>): Boolean = phrases.any { phrase -> phrase in this }
