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

private const val QUOTE: Char = '\''
private val reportedOnOutput: List<String> = listOf(
    "conflict (",
    "automatic merge failed",
    "nothing to commit",
    "no changes added to commit",
)
private val joining: Set<String> = setOf(
    "merge",
    "pull",
    "rebase",
    "cherry-pick",
    "revert",
    "stash",
    "switch",
    "checkout",
    "branch",
    "reset",
    "restore",
    "commit",
)
private val notARepository: List<String> = listOf("not a git repository")
private val authentication: List<String> = listOf(
    "authentication failed",
    "could not read username",
    "could not read password",
    "terminal prompts disabled",
    "permission denied (publickey",
    "invalid username or password",
    "host key verification failed",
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
    "not something we can merge",
    "'' not found",
    "'' does not exist",
)
private val exists: List<String> = listOf("already exists")
private val conflict: List<String> = listOf(
    "conflict (",
    "automatic merge failed",
    "would be overwritten",
    "not possible to fast-forward",
    "divergent branches",
    "you have unmerged paths",
    "unmerged files",
    "needs merge",
    "cannot pull with rebase",
    "is not fully merged",
    "could not apply",
)

private val rules: List<ClassificationRule> = listOf(
    ClassificationRule(notARepository, commands = null) { GitFailure.NotARepository },
    ClassificationRule(authentication, commands = null) { detail -> GitFailure.AuthenticationFailed(detail) },
    ClassificationRule(nothingToCommit, commands = setOf("commit")) { GitFailure.NothingToCommit },
    ClassificationRule(exists, commands = null) { detail -> GitFailure.AlreadyExists(detail) },
    ClassificationRule(conflict, commands = joining) { detail -> GitFailure.Conflict(detail) },
    ClassificationRule(unknown, commands = null) { detail -> GitFailure.UnknownRevision(detail) },
)

internal fun classify(output: GitOutput, subcommand: String): GitFailure {
    val lines = diagnosticsOf(output)
    val detail = output.error.take(GitLimits.MAX_DETAIL_LENGTH)
    val applies: (ClassificationRule) -> Boolean = { rule -> rule.commands?.contains(subcommand) != false }
    val rule = rules.filter(applies).firstOrNull { rule -> lines.any { line -> line.mentions(rule.phrases) } }
    val failure = rule?.run { failure(detail) }
    return failure ?: GitFailure.Failed(exitCode = output.exitCode, detail = detail)
}

private fun diagnosticsOf(output: GitOutput): List<String> {
    val written = linesOf(output.error).filterNot { line -> line.first().isWhitespace() }
    val reported = linesOf(output.output).filter { line -> line.lowercase().startsWith(reportedOnOutput) }
    return (written + reported).map { line -> withoutQuoted(line.lowercase()) }
}

private fun String.startsWith(prefixes: List<String>): Boolean = prefixes.any { prefix -> startsWith(prefix) }

private fun String.mentions(phrases: List<String>): Boolean = phrases.any { phrase -> phrase in this }

private fun withoutQuoted(line: String): String = buildString {
    var isQuoted = false
    line.forEach { character ->
        val isQuote = character == QUOTE
        if (isQuote || !isQuoted) append(character)
        isQuoted = isQuoted != isQuote
    }
}
