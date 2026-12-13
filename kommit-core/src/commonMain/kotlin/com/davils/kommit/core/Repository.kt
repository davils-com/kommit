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

import com.davils.kommit.core.history.Commit
import com.davils.kommit.core.history.FileChange
import com.davils.kommit.core.history.Signature
import com.davils.kommit.core.internal.END_OF_OPTIONS
import com.davils.kommit.core.internal.GitRunner
import com.davils.kommit.core.internal.LOG_FORMAT
import com.davils.kommit.core.internal.PATHS
import com.davils.kommit.core.internal.RepositoryCalls
import com.davils.kommit.core.internal.flag
import com.davils.kommit.core.internal.parseLog
import com.davils.kommit.core.internal.parseNumstat
import com.davils.kommit.core.internal.parseStatus
import com.davils.kommit.core.ref.Branches
import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.ref.Remotes
import com.davils.kommit.core.ref.Revision
import com.davils.kommit.core.ref.Tags
import com.davils.kommit.core.status.Status
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.map
import com.davils.kore.core.text.SafeText

private const val QUIET: String = "--quiet"
private const val NOTHING_STASHED: String = "No local changes to save"
private const val COUNT_MESSAGE: String = "A count lies between 1 and ${GitLimits.MAX_LOG_COUNT}"
private const val HEAD_COMMIT: String = "HEAD^{commit}"

/**
 * A git repository that [Git.open], [Git.init] or [Git.clone] returned.
 *
 * Every operation runs git in [root] and returns an [Outcome] that holds its result or a [GitFailure]; a failure of
 * git is never thrown. An argument that breaks a limit of [GitLimits] or of the commands of `knot-process` is a
 * mistake of the caller and throws before git starts. Paths are relative to [root] and always reach git as literal
 * paths after `--`, never as patterns or options.
 *
 * A repository is thread-safe, but git itself locks the index: two operations that write it at the same time can fail
 * as [GitFailure.Failed].
 *
 * @property root the absolute path of the top of the working tree, or of the repository itself when it is bare.
 * @property isBare whether the repository has no working tree.
 * @since 1.0.0
 */
public class Repository internal constructor(public val root: String, public val isBare: Boolean, runner: GitRunner) {
    private val calls: RepositoryCalls = RepositoryCalls(root, runner)

    /**
     * The local branches.
     *
     * @since 1.0.0
     */
    public val branches: Branches = Branches(calls)

    /**
     * The tags.
     *
     * @since 1.0.0
     */
    public val tags: Tags = Tags(calls)

    /**
     * The remotes, and fetching, pulling and pushing.
     *
     * @since 1.0.0
     */
    public val remotes: Remotes = Remotes(calls)

    /**
     * The configuration of the repository.
     *
     * @since 1.0.0
     */
    public val config: RepositoryConfig = RepositoryConfig(calls)

    /**
     * Reads the state of the working tree: the branch, its distance from its upstream and every staged, changed,
     * untracked and conflicting file.
     *
     * @return the state.
     * @since 1.0.0
     */
    public suspend fun status(): Outcome<Status, GitFailure> =
        calls.read(listOf("status", "--porcelain=v2", "-z", "--branch", "--untracked-files=all"), ::parseStatus)

    /**
     * Stages [paths], new files included.
     *
     * @param paths the files or directories, relative to [root].
     * @return nothing, or why it failed, such as [GitFailure.UnknownRevision] for a path that does not exist.
     * @throws IllegalArgumentException if [paths] is empty or breaks [GitLimits.MAX_PATHS] or
     * [GitLimits.MAX_PATH_LENGTH].
     * @since 1.0.0
     */
    public suspend fun add(paths: List<String>): Outcome<Unit, GitFailure> {
        requirePaths(paths)
        return calls.change(listOf("add", PATHS) + paths)
    }

    /**
     * Stages every change of the working tree: new, changed and deleted files.
     *
     * @return nothing, or why it failed.
     * @since 1.0.0
     */
    public suspend fun addAll(): Outcome<Unit, GitFailure> = calls.change(listOf("add", "--all"))

    /**
     * Removes [paths] from the index and, unless [isKeepingFiles], from the working tree.
     *
     * @param paths the files, relative to [root].
     * @param isKeepingFiles whether the files stay in the working tree, untracked.
     * @return nothing, or why it failed.
     * @throws IllegalArgumentException if [paths] is empty or breaks [GitLimits.MAX_PATHS] or
     * [GitLimits.MAX_PATH_LENGTH].
     * @since 1.0.0
     */
    public suspend fun remove(paths: List<String>, isKeepingFiles: Boolean = false): Outcome<Unit, GitFailure> {
        requirePaths(paths)
        val arguments = buildList {
            addAll(listOf("rm", QUIET))
            addAll(flag("--cached", isKeepingFiles))
            add(PATHS)
            addAll(paths)
        }
        return calls.change(arguments)
    }

    /**
     * Commits what is staged and returns the new commit.
     *
     * The message reaches git through its standard input, so its length does not depend on the limits of a command
     * line. The author is the one of the configuration of git unless [author] is given.
     *
     * @param message the message, 1 to [GitLimits.MAX_MESSAGE_LENGTH] characters without NUL.
     * @param author who the commit is recorded for, or `null`.
     * @param isAmending whether the commit replaces the last one.
     * @param isEmptyAllowed whether a commit with nothing staged is made anyway.
     * @return the id of the commit, or [GitFailure.NothingToCommit].
     * @throws IllegalArgumentException if [message] breaks its rules.
     * @since 1.0.0
     */
    public suspend fun commit(
        message: String,
        author: Signature? = null,
        isAmending: Boolean = false,
        isEmptyAllowed: Boolean = false,
    ): Outcome<ObjectId, GitFailure> {
        requireMessage(message)
        val authored = listOfNotNull(author?.let { signature -> "--author=${signature.toArgument()}" })
        val arguments = buildList {
            addAll(listOf("commit", QUIET, "--file=-"))
            addAll(authored)
            addAll(flag("--amend", isAmending))
            addAll(flag("--allow-empty", isEmptyAllowed))
        }
        val committed = calls.change(arguments, input = message)
        return committed.flatMap { resolve(Revision(HEAD_COMMIT)) }
    }

    /**
     * Resolves [revision] to the id of the object it names.
     *
     * @param revision the revision, such as `HEAD` or `v1.0.0^{commit}`.
     * @return the id, or [GitFailure.UnknownRevision].
     * @since 1.0.0
     */
    public suspend fun resolve(revision: Revision): Outcome<ObjectId, GitFailure> {
        val arguments = listOf("rev-parse", "--verify", END_OF_OPTIONS, revision.value)
        return calls.read(arguments) { output -> ObjectId.parseOrNull(output.trim()) }
    }

    /**
     * Reads the history of [revision], newest first.
     *
     * @param revision where to start, such as `main` or the range `v1.0.0..HEAD`; `null` for `HEAD`.
     * @param maxCount the most commits to read, between 1 and [GitLimits.MAX_LOG_COUNT]; 100 by default.
     * @param paths only the commits that change these paths, relative to [root]; all commits if empty.
     * @return the commits, or [GitFailure.UnknownRevision], also for a repository without commits.
     * @throws IllegalArgumentException if [maxCount] or [paths] break their limits.
     * @since 1.0.0
     */
    public suspend fun log(
        revision: Revision? = null,
        maxCount: Int = DEFAULT_LOG_COUNT,
        paths: List<String> = emptyList(),
    ): Outcome<List<Commit>, GitFailure> {
        require(maxCount in 1..GitLimits.MAX_LOG_COUNT) { COUNT_MESSAGE }
        requirePaths(paths, isEmptyAllowed = true)
        val arguments = buildList {
            addAll(listOf("log", "-z", LOG_FORMAT, "--max-count=$maxCount", END_OF_OPTIONS))
            addAll(listOfNotNull(revision?.value))
            add(PATHS)
            addAll(paths)
        }
        return calls.read(arguments, ::parseLog)
    }

    /**
     * Reads which files differ and by how many lines, with renames detected.
     *
     * Without revisions it compares the working tree with the index, or, with [isStaged], the index with `HEAD`. With
     * [from] alone it compares the working tree, or the index, with [from]; with both it compares the two revisions.
     *
     * @param from the older side, or `null`.
     * @param to the newer side, or `null`; only used with [from].
     * @param isStaged whether the index is compared instead of the working tree.
     * @param paths only these paths, relative to [root]; all paths if empty.
     * @return the changed files.
     * @throws IllegalArgumentException if [paths] breaks its limits.
     * @since 1.0.0
     */
    public suspend fun diff(
        from: Revision? = null,
        to: Revision? = null,
        isStaged: Boolean = false,
        paths: List<String> = emptyList(),
    ): Outcome<List<FileChange>, GitFailure> {
        requirePaths(paths, isEmptyAllowed = true)
        val revisions = listOfNotNull(from?.value, to?.value.takeIf { from != null })
        val arguments = buildList {
            addAll(listOf("diff", "--numstat", "-z", "--find-renames"))
            addAll(flag("--cached", isStaged))
            add(END_OF_OPTIONS)
            addAll(revisions)
            add(PATHS)
            addAll(paths)
        }
        return calls.read(arguments, ::parseNumstat)
    }

    /**
     * Saves the changes of the working tree and the index on the stash and resets both to `HEAD`.
     *
     * @param message the message of the stash entry, or `null` for the default of git.
     * @return whether anything was saved; `false` when there were no changes.
     * @throws IllegalArgumentException if [message] is empty, too long or holds NUL.
     * @since 1.0.0
     */
    public suspend fun stash(message: String? = null): Outcome<Boolean, GitFailure> {
        message?.let(::requireMessage)
        val arguments = listOf("stash", "push") + listOfNotNull(message?.let { text -> "--message=$text" })
        return calls.run(arguments).map { output -> NOTHING_STASHED !in output.output }
    }

    /**
     * Applies the newest stash entry to the working tree and drops it.
     *
     * @return nothing, or why it failed, such as [GitFailure.Conflict]; a conflicting entry is kept.
     * @since 1.0.0
     */
    public suspend fun popStash(): Outcome<Unit, GitFailure> = calls.change(listOf("stash", "pop", QUIET))

    /**
     * Returns the root, escaped.
     *
     * @return the repository.
     * @since 1.0.0
     */
    @OptIn(DavilsInternal::class)
    override fun toString(): String = "Repository(${SafeText.quoted(root)}, isBare=$isBare)"

    /**
     * The defaults of a repository.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The default count of [log].
         *
         * @since 1.0.0
         */
        public const val DEFAULT_LOG_COUNT: Int = 100
    }
}
