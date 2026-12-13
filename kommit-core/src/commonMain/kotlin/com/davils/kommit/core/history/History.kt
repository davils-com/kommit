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

package com.davils.kommit.core.history

import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.internal.END_OF_OPTIONS
import com.davils.kommit.core.internal.LOG_FORMAT
import com.davils.kommit.core.internal.MISSING_EXIT_CODE
import com.davils.kommit.core.internal.NEWLINE
import com.davils.kommit.core.internal.PATHS
import com.davils.kommit.core.internal.RepositoryCalls
import com.davils.kommit.core.internal.flag
import com.davils.kommit.core.internal.parseAheadBehind
import com.davils.kommit.core.internal.parseBlame
import com.davils.kommit.core.internal.parseCommit
import com.davils.kommit.core.internal.parseDescription
import com.davils.kommit.core.internal.parseLog
import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.ref.Revision
import com.davils.kommit.core.requirePaths
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.failureOrNull
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.map
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

private const val MERGE_BASE: String = "merge-base"
private const val LINES_MESSAGE: String = "Lines are counted from 1, and a range does not end before it starts"

/**
 * The history of a [com.davils.kommit.core.Repository]: queries over the commits, how revisions relate and who last
 * changed a line.
 *
 * It is thread-safe; every operation suspends while git runs.
 *
 * @since 1.0.0
 */
public class History internal constructor(private val calls: RepositoryCalls) {
    /**
     * Reads the commits the query in [block] describes, newest first.
     *
     * @param block the query.
     * @return the commits, or [GitFailure.UnknownRevision], also for a repository without commits.
     * @throws com.davils.kore.core.validation.report.ValidationException if the query breaks a limit of [LogQuery].
     * @since 1.0.0
     */
    public suspend fun log(block: LogQueryBuilder.() -> Unit): Outcome<List<Commit>, GitFailure> {
        val builder = LogQueryBuilder()
        builder.block()
        return log(builder.build())
    }

    /**
     * Reads the commits [query] describes, newest first.
     *
     * @param query the query.
     * @return the commits, or [GitFailure.UnknownRevision], also for a repository without commits.
     * @since 1.0.0
     */
    public suspend fun log(query: LogQuery): Outcome<List<Commit>, GitFailure> =
        calls.read(argumentsOf(query), ::parseLog)

    /**
     * Streams the commits [query] describes, newest first, while git still reads them.
     *
     * Unlike [log], the output is not bounded by `GitBuilder.outputLimit` but by [LogQuery.maxCount] and, per commit,
     * by [com.davils.kommit.core.GitLimits.MAX_RECORD_LENGTH]. The flow is cold: every collection runs git anew, and a
     * collection that stops early ends git. A failure is the last element; a commit that cannot be read is
     * [GitFailure.Unreadable] and ends the flow.
     *
     * @param query the query.
     * @return the commits, each as a success, then a failure if git failed.
     * @since 1.0.0
     */
    public fun stream(query: LogQuery): Flow<Outcome<Commit, GitFailure>> = flow {
        var isReadable = true
        val streamed = calls.stream(argumentsOf(query)) { record ->
            val commit = parseCommit(record)
            isReadable = commit != null
            commit?.let { read -> emit(Outcome.Success(read)) }
            isReadable
        }
        val failure = GitFailure.Unreadable.takeUnless { isReadable } ?: streamed.failureOrNull()
        failure?.let { found -> emit(Outcome.Failure(found)) }
    }

    /**
     * Streams the commits the query in [block] describes; see [stream].
     *
     * @param block the query.
     * @return the commits, each as a success, then a failure if git failed.
     * @throws com.davils.kore.core.validation.report.ValidationException if the query breaks a limit of [LogQuery].
     * @since 1.0.0
     */
    public fun stream(block: LogQueryBuilder.() -> Unit): Flow<Outcome<Commit, GitFailure>> {
        val builder = LogQueryBuilder()
        builder.block()
        return stream(builder.build())
    }

    private fun argumentsOf(query: LogQuery): List<String> = buildList {
        addAll(listOf("log", "-z", LOG_FORMAT, "--max-count=${query.maxCount}", "--skip=${query.skip}"))
        addAll(listOfNotNull(query.since?.let { time -> "--since=@${time.epochSeconds}" }))
        addAll(listOfNotNull(query.until?.let { time -> "--until=@${time.epochSeconds}" }))
        addAll(query.author?.let { text -> listOf("--author=$text", "--fixed-strings") }.orEmpty())
        addAll(flag("--first-parent", query.isFirstParent))
        addAll(flag("--no-merges", query.isExcludingMerges))
        addAll(flag("--follow", query.isFollowingRenames))
        add(END_OF_OPTIONS)
        addAll(listOfNotNull(query.revision?.value))
        addAll(query.excluded.map { revision -> "^$revision" })
        add(PATHS)
        addAll(query.paths)
    }

    /**
     * Finds the best common ancestor of [first] and [second].
     *
     * @param first one revision.
     * @param second the other revision.
     * @return the commit, `null` for histories without a common commit, or [GitFailure.UnknownRevision].
     * @since 1.0.0
     */
    public suspend fun mergeBase(first: Revision, second: Revision): Outcome<ObjectId?, GitFailure> {
        val arguments = listOf(MERGE_BASE, END_OF_OPTIONS, first.value, second.value)
        val found = calls.run(arguments, accepted = setOf(MISSING_EXIT_CODE))
        return found.flatMap { output -> baseOf(output.exitCode, output.output) }
    }

    /**
     * Tells whether [ancestor] is in the history of [descendant]; a commit is its own ancestor.
     *
     * @param ancestor the possible ancestor.
     * @param descendant the possible descendant.
     * @return the answer, or [GitFailure.UnknownRevision].
     * @since 1.0.0
     */
    public suspend fun isAncestor(ancestor: Revision, descendant: Revision): Outcome<Boolean, GitFailure> {
        val arguments = listOf(MERGE_BASE, "--is-ancestor", END_OF_OPTIONS, ancestor.value, descendant.value)
        val checked = calls.run(arguments, accepted = setOf(MISSING_EXIT_CODE))
        return checked.map { output -> output.exitCode == 0 }
    }

    /**
     * Counts the commits only [first] has and the commits only [second] has, such as a branch against its upstream.
     *
     * @param first the revision whose own commits are [AheadBehind.ahead].
     * @param second the revision whose own commits are [AheadBehind.behind].
     * @return the counts, or [GitFailure.UnknownRevision].
     * @since 1.0.0
     */
    public suspend fun count(first: Revision, second: Revision): Outcome<AheadBehind, GitFailure> {
        val range = "${first.value}...${second.value}"
        val arguments = listOf("rev-list", "--left-right", "--count", END_OF_OPTIONS, range, PATHS)
        return calls.read(arguments, ::parseAheadBehind)
    }

    /**
     * Names [revision] after the nearest tag, such as `v1.2.0-3-gabc1234`.
     *
     * @param revision the revision.
     * @param isUsingLightweightTags whether lightweight tags count, too, not only annotated ones.
     * @return the name, or why it failed, such as [GitFailure.Failed] when no tag is reachable.
     * @since 1.0.0
     */
    public suspend fun describe(
        revision: Revision,
        isUsingLightweightTags: Boolean = false,
    ): Outcome<String, GitFailure> {
        val arguments = buildList {
            add("describe")
            addAll(flag("--tags", isUsingLightweightTags))
            addAll(listOf(END_OF_OPTIONS, revision.value))
        }
        return calls.read(arguments, ::parseDescription)
    }

    /**
     * Reads which commit last changed each line of [path].
     *
     * @param path the file, relative to the root.
     * @param revision the version of the file; the working tree if `null`, where uncommitted lines show a zero id.
     * @param lines the lines to read, counted from 1; every line if `null`.
     * @return the lines in order, or why it failed, such as [GitFailure.UnknownRevision].
     * @throws IllegalArgumentException if [path] or [lines] break their limits.
     * @since 1.0.0
     */
    public suspend fun blame(
        path: String,
        revision: Revision? = null,
        lines: IntRange? = null,
    ): Outcome<List<BlameLine>, GitFailure> {
        requirePaths(listOf(path))
        lines?.let { range -> require(range.first >= 1 && !range.isEmpty()) { LINES_MESSAGE } }
        val arguments = buildList {
            addAll(listOf("blame", "--porcelain"))
            addAll(lines?.let { range -> listOf("-L", "${range.first},${range.last}") }.orEmpty())
            addAll(listOfNotNull(revision?.value))
            addAll(listOf(PATHS, path))
        }
        return calls.read(arguments, ::parseBlame)
    }

    /**
     * Returns the name of the type.
     *
     * @return `History`.
     * @since 1.0.0
     */
    override fun toString(): String = "History"

    private fun baseOf(exitCode: Int, output: String): Outcome<ObjectId?, GitFailure> {
        val base = ObjectId.parseOrNull(output.trimEnd(NEWLINE))
        if (exitCode == 0 && base == null) return Outcome.Failure(GitFailure.Unreadable)
        return Outcome.Success(base)
    }
}
