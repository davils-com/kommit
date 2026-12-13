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

import com.davils.kommit.core.diff.DiffOptions
import com.davils.kommit.core.diff.DiffOptionsBuilder
import com.davils.kommit.core.diff.Patch
import com.davils.kommit.core.history.Commit
import com.davils.kommit.core.history.FileChange
import com.davils.kommit.core.history.History
import com.davils.kommit.core.history.Signature
import com.davils.kommit.core.internal.END_OF_OPTIONS
import com.davils.kommit.core.internal.GitRunner
import com.davils.kommit.core.internal.Joining
import com.davils.kommit.core.internal.LOG_FORMAT
import com.davils.kommit.core.internal.PATCH_OPTIONS
import com.davils.kommit.core.internal.PATHS
import com.davils.kommit.core.internal.RepositoryCalls
import com.davils.kommit.core.internal.flag
import com.davils.kommit.core.internal.parseClean
import com.davils.kommit.core.internal.parseLog
import com.davils.kommit.core.internal.parseNumstat
import com.davils.kommit.core.internal.parsePatch
import com.davils.kommit.core.merge.MergeMode
import com.davils.kommit.core.merge.MergeResult
import com.davils.kommit.core.merge.Operations
import com.davils.kommit.core.ref.Branches
import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.ref.Remotes
import com.davils.kommit.core.ref.Revision
import com.davils.kommit.core.ref.Tags
import com.davils.kommit.core.stash.Stashes
import com.davils.kommit.core.status.Status
import com.davils.kommit.core.submodule.Submodules
import com.davils.kommit.core.worktree.Worktrees
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.map
import com.davils.kore.core.text.SafeText

private const val QUIET: String = "--quiet"
private const val COUNT_MESSAGE: String = "A count lies between 1 and ${GitLimits.MAX_LOG_COUNT}"
private const val HEAD_COMMIT: String = "HEAD^{commit}"
private const val HEAD: String = "HEAD"
private const val DEFAULT_CONTEXT_LINES: Int = 3
private const val CONTEXT_MESSAGE: String = "Context lines lie between 0 and ${GitLimits.MAX_CONTEXT_LINES}"
private const val CACHED: String = "--cached"
private const val PLACE_MESSAGE: String = "Restore the index, the working tree or both"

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
 * @property gitDirectory the absolute path of the git directory, such as `<root>/.git`; [root] itself when the
 * repository is bare.
 * @property isBare whether the repository has no working tree.
 * @since 1.0.0
 */
public class Repository internal constructor(
    public val root: String,
    public val gitDirectory: String,
    public val isBare: Boolean,
    runner: GitRunner,
) {
    private val calls: RepositoryCalls = RepositoryCalls(root, runner)
    private val joining: Joining = Joining(calls)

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
    public val remotes: Remotes = Remotes(calls, joining)

    /**
     * The configuration of the repository.
     *
     * @since 1.0.0
     */
    public val config: RepositoryConfig = RepositoryConfig(calls)

    /**
     * The stash.
     *
     * @since 1.0.0
     */
    public val stashes: Stashes = Stashes(calls, joining)

    /**
     * The merge, rebase, cherry-pick or revert the repository is in the middle of.
     *
     * @since 1.0.0
     */
    public val operations: Operations = Operations(calls, joining, gitDirectory)

    /**
     * The history: queries over the commits, merge bases, counts, descriptions and blame.
     *
     * @since 1.0.0
     */
    public val history: History = History(calls)

    /**
     * The files as git stores them: their bytes, their text and whether they exist.
     *
     * @since 1.0.0
     */
    public val contents: Contents = Contents(calls)

    /**
     * The submodules: their list and their update.
     *
     * @since 1.0.0
     */
    public val submodules: Submodules = Submodules(calls)

    /**
     * The working trees: the main one and the linked ones, their list, adding and removing.
     *
     * @since 1.0.0
     */
    public val worktrees: Worktrees = Worktrees(calls)

    /**
     * Reads the state of the working tree: the branch, its distance from its upstream and every staged, changed,
     * untracked and conflicting file.
     *
     * @return the state.
     * @since 1.0.0
     */
    public suspend fun status(): Outcome<Status, GitFailure> = calls.status()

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
            addAll(flag(CACHED, isKeepingFiles))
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
            addAll(flag(CACHED, isStaged))
            add(END_OF_OPTIONS)
            addAll(revisions)
            add(PATHS)
            addAll(paths)
        }
        return calls.read(arguments, ::parseNumstat)
    }

    /**
     * Moves the current branch to [revision] and resets what [mode] names.
     *
     * [ResetMode.Hard] drops every change to tracked files without a trace; [ResetMode.Keep] refuses instead.
     *
     * @param revision where the branch moves to; `HEAD` by default, which only resets the index or the working tree.
     * @param mode what is reset besides the branch.
     * @return nothing, or why it failed, such as [GitFailure.UnknownRevision] or [GitFailure.Conflict].
     * @since 1.0.0
     */
    public suspend fun reset(
        revision: Revision = Revision(HEAD),
        mode: ResetMode = ResetMode.Mixed,
    ): Outcome<Unit, GitFailure> =
        calls.change(listOf("reset", QUIET, mode.option, END_OF_OPTIONS, revision.value, PATHS))

    /**
     * Restores [paths] from [source], in the index if [isStaged], in the working tree if [isWorkingTree].
     *
     * @param paths the paths, relative to [root]; literal, never patterns.
     * @param source where the content comes from; the index for the working tree and `HEAD` for the index if `null`.
     * @param isStaged whether the index is restored.
     * @param isWorkingTree whether the working tree is restored.
     * @return nothing, or why it failed, such as [GitFailure.UnknownRevision].
     * @throws IllegalArgumentException if [paths] break their limits or neither place is restored.
     * @since 1.0.0
     */
    public suspend fun restore(
        paths: List<String>,
        source: Revision? = null,
        isStaged: Boolean = false,
        isWorkingTree: Boolean = true,
    ): Outcome<Unit, GitFailure> {
        requirePaths(paths)
        require(isStaged || isWorkingTree) { PLACE_MESSAGE }
        val arguments = buildList {
            add("restore")
            addAll(listOfNotNull(source?.let { revision -> "--source=$revision" }))
            addAll(flag("--staged", isStaged))
            addAll(flag("--worktree", isWorkingTree))
            add(PATHS)
            addAll(paths)
        }
        return calls.change(arguments)
    }

    /**
     * Removes the files git does not track, or only lists them if [isDryRun].
     *
     * A nested repository is never removed.
     *
     * @param isDirectories whether untracked directories are removed as well.
     * @param isIgnored whether ignored files are removed as well.
     * @param isDryRun whether nothing is removed and the paths are only listed.
     * @return the paths removed, or that would be removed, relative to [root]; a directory ends in `/`.
     * @since 1.0.0
     */
    public suspend fun clean(
        isDirectories: Boolean = false,
        isIgnored: Boolean = false,
        isDryRun: Boolean = false,
    ): Outcome<List<String>, GitFailure> {
        val arguments = buildList {
            add("clean")
            add("--dry-run".takeIf { isDryRun } ?: "--force")
            addAll(flag("-d", isDirectories))
            addAll(flag("-x", isIgnored))
        }
        return calls.read(arguments, ::parseClean)
    }

    /**
     * Moves or renames the tracked file [from] to [to], in the working tree and in the index.
     *
     * @param from the path, relative to [root].
     * @param to the new path, relative to [root].
     * @return nothing, or why it failed.
     * @throws IllegalArgumentException if a path breaks its limits.
     * @since 1.0.0
     */
    public suspend fun move(from: String, to: String): Outcome<Unit, GitFailure> {
        requirePaths(listOf(from, to))
        return calls.change(listOf("mv", PATHS, from, to))
    }

    /**
     * Checks out [revision] without a branch, as a detached `HEAD`.
     *
     * @param revision the commit.
     * @return nothing, or why it failed, such as [GitFailure.Conflict] when local changes would be overwritten.
     * @since 1.0.0
     */
    public suspend fun checkout(revision: Revision): Outcome<Unit, GitFailure> =
        calls.change(listOf("switch", QUIET, "--detach", END_OF_OPTIONS, revision.value))

    /**
     * Compares two states of the repository line by line, as the block of [DiffOptionsBuilder] describes them.
     *
     * @param block the options.
     * @return the patch, or why it failed, such as [GitFailure.UnknownRevision].
     * @throws com.davils.kore.core.validation.report.ValidationException if the options break a limit.
     * @since 1.0.0
     */
    public suspend fun patch(block: DiffOptionsBuilder.() -> Unit = {}): Outcome<Patch, GitFailure> {
        val builder = DiffOptionsBuilder()
        builder.block()
        return patch(builder.build())
    }

    /**
     * Compares two states of the repository line by line, as [options] describe them.
     *
     * @param options the options.
     * @return the patch, or why it failed, such as [GitFailure.UnknownRevision].
     * @since 1.0.0
     */
    public suspend fun patch(options: DiffOptions): Outcome<Patch, GitFailure> {
        val revisions = listOfNotNull(options.from?.value, options.to?.value)
        val arguments = buildList {
            add("diff")
            addAll(PATCH_OPTIONS)
            addAll(options.arguments)
            addAll(flag(CACHED, options.isStaged))
            add(END_OF_OPTIONS)
            addAll(revisions)
            add(PATHS)
            addAll(options.paths)
        }
        return calls.read(arguments, ::parsePatch)
    }

    /**
     * Reads what [commit] changed against its first parent, or everything for a root commit; nothing for a merge.
     *
     * @param commit the commit.
     * @param contextLines how many unchanged lines surround each change, between 0 and
     * [GitLimits.MAX_CONTEXT_LINES].
     * @return the patch, or why it failed, such as [GitFailure.UnknownRevision].
     * @throws IllegalArgumentException if [contextLines] breaks its limit.
     * @since 1.0.0
     */
    public suspend fun changes(
        commit: Revision,
        contextLines: Int = DEFAULT_CONTEXT_LINES,
    ): Outcome<Patch, GitFailure> {
        require(contextLines in 0..GitLimits.MAX_CONTEXT_LINES) { CONTEXT_MESSAGE }
        val arguments = buildList {
            addAll(listOf("diff-tree", "--root", "-r", "--no-commit-id", "--find-renames", "-U$contextLines"))
            addAll(PATCH_OPTIONS)
            addAll(listOf(END_OF_OPTIONS, commit.value, PATHS))
        }
        return calls.read(arguments, ::parsePatch)
    }

    /**
     * Joins [revision] into the current branch.
     *
     * @param revision what to merge, such as a branch or a commit.
     * @param mode whether the merge may fast-forward; [MergeMode.FastForward] by default.
     * @param message the message of a merge commit, or `null` for the default of git; unused for a fast-forward.
     * @return what the merge did, [MergeResult.Conflicted] when it stopped at conflicts, or [GitFailure.Conflict]
     * when local changes would be overwritten or [mode] refuses the merge.
     * @throws IllegalArgumentException if [message] is empty, too long or holds NUL.
     * @since 1.0.0
     */
    public suspend fun merge(
        revision: Revision,
        mode: MergeMode = MergeMode.FastForward,
        message: String? = null,
    ): Outcome<MergeResult, GitFailure> {
        message?.let(::requireMessage)
        val option = when (mode) {
            MergeMode.FastForward -> "--ff"
            MergeMode.FastForwardOnly -> "--ff-only"
            MergeMode.NoFastForward -> "--no-ff"
        }
        val merged = joining.join(listOf("merge", option, "--no-edit", END_OF_OPTIONS, revision.value))
        return merged.flatMap { result -> namedOf(result, message) }
    }

    /**
     * Replays the commits of the current branch that [upstream] does not contain on top of [onto], without asking.
     *
     * @param upstream the branch the commits are compared with.
     * @param onto where the commits are replayed, or `null` for [upstream].
     * @return what the rebase did, or [MergeResult.Conflicted] when it stopped at a conflict.
     * @since 1.0.0
     */
    public suspend fun rebase(upstream: Revision, onto: Revision? = null): Outcome<MergeResult, GitFailure> {
        val arguments = buildList {
            add("rebase")
            addAll(listOfNotNull(onto?.let { target -> "--onto=$target" }))
            addAll(listOf(END_OF_OPTIONS, upstream.value))
        }
        return joining.join(arguments)
    }

    /**
     * Applies the changes of [commits] on top of the current branch, one new commit each, in the given order.
     *
     * @param commits the commits, 1 to [GitLimits.MAX_COMMITS_PER_OPERATION].
     * @return what the cherry-pick did, or [MergeResult.Conflicted] when it stopped at a conflict.
     * @throws IllegalArgumentException if [commits] is empty or too long.
     * @since 1.0.0
     */
    public suspend fun cherryPick(commits: List<Revision>): Outcome<MergeResult, GitFailure> {
        requireCommits(commits)
        return joining.join(listOf("cherry-pick", END_OF_OPTIONS) + commits.map { commit -> commit.value })
    }

    /**
     * Undoes the changes of [commits] on the current branch, one new commit each, in the given order.
     *
     * @param commits the commits, 1 to [GitLimits.MAX_COMMITS_PER_OPERATION].
     * @return what the revert did, or [MergeResult.Conflicted] when it stopped at a conflict.
     * @throws IllegalArgumentException if [commits] is empty or too long.
     * @since 1.0.0
     */
    public suspend fun revert(commits: List<Revision>): Outcome<MergeResult, GitFailure> {
        requireCommits(commits)
        return joining.join(listOf("revert", "--no-edit", END_OF_OPTIONS) + commits.map { commit -> commit.value })
    }

    /**
     * Returns the root, escaped.
     *
     * @return the repository.
     * @since 1.0.0
     */
    @OptIn(DavilsInternal::class)
    override fun toString(): String = "Repository(${SafeText.quoted(root)}, isBare=$isBare)"

    private suspend fun namedOf(result: MergeResult, message: String?): Outcome<MergeResult, GitFailure> {
        if (result !is MergeResult.Merged || message == null) return Outcome.Success(result)
        val amended = calls.change(listOf("commit", QUIET, "--amend", "--file=-"), input = message)
        return amended.flatMap { resolve(Revision(HEAD_COMMIT)) }.map { head -> MergeResult.Merged(head) }
    }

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
