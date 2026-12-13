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

@file:OptIn(DavilsInternal::class)

package com.davils.kommit.core.ref

import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.GitLimits
import com.davils.kommit.core.PullStrategy
import com.davils.kommit.core.internal.END_OF_OPTIONS
import com.davils.kommit.core.internal.GitOutput
import com.davils.kommit.core.internal.Joining
import com.davils.kommit.core.internal.MISSING_EXIT_CODE
import com.davils.kommit.core.internal.RepositoryCalls
import com.davils.kommit.core.internal.classify
import com.davils.kommit.core.internal.flag
import com.davils.kommit.core.internal.parsePush
import com.davils.kommit.core.internal.parseRemoteRefs
import com.davils.kommit.core.internal.parseRemotes
import com.davils.kommit.core.merge.MergeResult
import com.davils.kommit.core.transfer.TransferProgress
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.map

private const val REMOTE: String = "remote"
private const val QUIET: String = "--quiet"
private const val PROGRESS: String = "--progress"
private const val PUSH: String = "push"
private const val PORCELAIN: String = "--porcelain"
private const val DEPTH_MESSAGE: String = "A depth lies between 1 and ${GitLimits.MAX_DEPTH}"
private const val URL_PATTERN: String = "^remote\\..*\\.url$"

/**
 * The remotes of a [com.davils.kommit.core.Repository]: listing, adding and removing them, and fetching, pulling and
 * pushing.
 *
 * The operations that talk to a remote run with the network timeout of [com.davils.kommit.core.GitBuilder]. Git never
 * asks for a password: credentials come from the credential helpers or the SSH agent of the user, or from
 * [com.davils.kommit.core.GitBuilder.authorization]; missing ones fail as [GitFailure.AuthenticationFailed]. It is
 * thread-safe; every operation suspends while git runs.
 *
 * @since 1.0.0
 */
public class Remotes internal constructor(private val calls: RepositoryCalls, private val joining: Joining) {
    /**
     * Reads the remotes and their URLs.
     *
     * @return the remotes.
     * @since 1.0.0
     */
    public suspend fun list(): Outcome<List<Remote>, GitFailure> {
        val arguments = listOf("config", "--local", "-z", "--get-regexp", URL_PATTERN)
        val read = calls.run(arguments, accepted = setOf(MISSING_EXIT_CODE))
        return read.map { output -> parseRemotes(output.output) }
    }

    /**
     * Adds the remote [name] that fetches from [url].
     *
     * @param name the name of the remote.
     * @param url its URL.
     * @return nothing, or [GitFailure.AlreadyExists].
     * @since 1.0.0
     */
    public suspend fun add(name: RemoteName, url: RemoteUrl): Outcome<Unit, GitFailure> =
        calls.change(listOf(REMOTE, "add", END_OF_OPTIONS, name.value, url.value))

    /**
     * Removes the remote [name] and its remote-tracking branches.
     *
     * @param name the remote.
     * @return nothing, or why it failed.
     * @since 1.0.0
     */
    public suspend fun remove(name: RemoteName): Outcome<Unit, GitFailure> =
        calls.change(listOf(REMOTE, "remove", END_OF_OPTIONS, name.value))

    /**
     * Fetches from [remote].
     *
     * @param remote the remote, or `null` for the upstream of the current branch or `origin`.
     * @param isPruning whether remote-tracking branches that the remote deleted are deleted, too.
     * @param tags which tags come along.
     * @param depth how many commits of history a shallow fetch asks for, between 1 and [GitLimits.MAX_DEPTH]; the
     * whole history if `null`.
     * @param onProgress receives the progress while git runs, or `null`; it runs on the coroutine that reads the
     * output of git and must return quickly. A callback that throws is contained and logged at Warn.
     * @return nothing, or why it failed, such as [GitFailure.AuthenticationFailed].
     * @throws IllegalArgumentException if [depth] breaks its limit.
     * @since 1.0.0
     */
    public suspend fun fetch(
        remote: RemoteName? = null,
        isPruning: Boolean = false,
        tags: TagFetch = TagFetch.Following,
        depth: Int? = null,
        onProgress: ((TransferProgress) -> Unit)? = null,
    ): Outcome<Unit, GitFailure> {
        depth?.let { value -> require(value in 1..GitLimits.MAX_DEPTH) { DEPTH_MESSAGE } }
        val arguments = buildList {
            addAll(listOf("fetch", quietOrProgress(onProgress)))
            addAll(flag("--prune", isPruning))
            addAll(tags.options)
            addAll(listOfNotNull(depth?.let { value -> "--depth=$value" }))
            add(END_OF_OPTIONS)
            addAll(listOfNotNull(remote?.value))
        }
        return calls.run(arguments, isNetwork = true, onProgress = onProgress).map { }
    }

    /**
     * Fetches from [remote] and joins [branch] of it into the current branch as [strategy] says.
     *
     * @param remote the remote, or `null` for the upstream of the current branch.
     * @param branch the branch of the remote, or `null` for the upstream of the current branch; only used with
     * [remote].
     * @param strategy how the branches are joined; only a fast-forward by default.
     * @param onProgress receives the progress while git runs, or `null`; it runs on the coroutine that reads the
     * output of git and must return quickly. A callback that throws is contained and logged at Warn.
     * @return what the pull did, [MergeResult.Conflicted] when it stopped at conflicts, or why it failed, such as
     * [GitFailure.Conflict] when [PullStrategy.FastForwardOnly] refuses a branch that diverged.
     * @since 1.0.0
     */
    public suspend fun pull(
        remote: RemoteName? = null,
        branch: RefName? = null,
        strategy: PullStrategy = PullStrategy.FastForwardOnly,
        onProgress: ((TransferProgress) -> Unit)? = null,
    ): Outcome<MergeResult, GitFailure> {
        val option = when (strategy) {
            PullStrategy.FastForwardOnly -> "--ff-only"
            PullStrategy.Merge -> "--no-rebase"
            PullStrategy.Rebase -> "--rebase"
        }
        val arguments = buildList {
            addAll(listOf("pull", quietOrProgress(onProgress), option, END_OF_OPTIONS))
            addAll(listOfNotNull(remote?.value, branch?.value.takeIf { remote != null }))
        }
        return joining.join(arguments, isNetwork = true, onProgress = onProgress)
    }

    /**
     * Pushes [branch] to [remote] and reports what happened to every ref of the remote.
     *
     * @param remote the remote.
     * @param branch the branch to push, or `null` for what git pushes by default.
     * @param isForcedWithLease whether the remote branch is overwritten as long as it is where it was last fetched.
     * @param isSettingUpstream whether [branch] tracks the remote branch afterwards.
     * @param tags which tags go along.
     * @param onProgress receives the progress while git runs, or `null`; it runs on the coroutine that reads the
     * output of git and must return quickly. A callback that throws is contained and logged at Warn.
     * @return the report, or [GitFailure.Rejected] with the refs the remote rejected.
     * @since 1.0.0
     */
    public suspend fun push(
        remote: RemoteName,
        branch: RefName? = null,
        isForcedWithLease: Boolean = false,
        isSettingUpstream: Boolean = false,
        tags: TagPush = TagPush.None,
        onProgress: ((TransferProgress) -> Unit)? = null,
    ): Outcome<PushReport, GitFailure> {
        val arguments = buildList {
            addAll(listOf(PUSH, PORCELAIN))
            addAll(flag("--progress", onProgress != null))
            addAll(flag("--force-with-lease", isForcedWithLease))
            addAll(flag("--set-upstream", isSettingUpstream))
            addAll(tags.options)
            add(END_OF_OPTIONS)
            add(remote.value)
            addAll(listOfNotNull(branch?.value))
        }
        return pushed(arguments, onProgress)
    }

    /**
     * Pushes the tag [tag] to [remote].
     *
     * @param remote the remote.
     * @param tag the tag.
     * @return the report of git, or [GitFailure.Rejected] when the remote refuses the tag, such as one that exists.
     * @since 1.0.0
     */
    public suspend fun pushTag(remote: RemoteName, tag: RefName): Outcome<PushReport, GitFailure> =
        pushed(listOf(PUSH, PORCELAIN, END_OF_OPTIONS, remote.value, "refs/tags/$tag"))

    /**
     * Deletes the branch [branch] on [remote].
     *
     * @param remote the remote.
     * @param branch the branch on the remote.
     * @return the report of git, or why it failed, such as [GitFailure.Rejected].
     * @since 1.0.0
     */
    public suspend fun deleteRemoteBranch(remote: RemoteName, branch: RefName): Outcome<PushReport, GitFailure> =
        pushed(listOf(PUSH, PORCELAIN, "--delete", END_OF_OPTIONS, remote.value, branch.value))

    /**
     * Reads the references of [remote] over the network, without fetching anything.
     *
     * @param remote the remote.
     * @return the references in the order of the remote, or why it failed, such as [GitFailure.AuthenticationFailed].
     * @since 1.0.0
     */
    public suspend fun listRemote(remote: RemoteName): Outcome<List<RemoteRef>, GitFailure> {
        val listed = calls.run(listOf("ls-remote", END_OF_OPTIONS, remote.value), isNetwork = true)
        return listed.flatMap { output -> refsOf(output.output) }
    }

    /**
     * Changes the URL of the remote [name].
     *
     * @param name the remote.
     * @param url the new URL.
     * @return nothing, or why it failed, such as for a remote that does not exist.
     * @since 1.0.0
     */
    public suspend fun setUrl(name: RemoteName, url: RemoteUrl): Outcome<Unit, GitFailure> =
        calls.change(listOf(REMOTE, "set-url", END_OF_OPTIONS, name.value, url.value))

    /**
     * Renames the remote [from] to [to], with its remote-tracking branches and the upstreams that name it.
     *
     * @param from the remote.
     * @param to the new name.
     * @return nothing, or why it failed, such as [GitFailure.AlreadyExists].
     * @since 1.0.0
     */
    public suspend fun rename(from: RemoteName, to: RemoteName): Outcome<Unit, GitFailure> =
        calls.change(listOf(REMOTE, "rename", END_OF_OPTIONS, from.value, to.value))

    /**
     * Returns the name of the type.
     *
     * @return `Remotes`.
     * @since 1.0.0
     */
    override fun toString(): String = "Remotes"

    private suspend fun pushed(
        arguments: List<String>,
        onProgress: ((TransferProgress) -> Unit)? = null,
    ): Outcome<PushReport, GitFailure> {
        val pushed = calls.run(
            arguments = arguments,
            isNetwork = true,
            accepted = setOf(MISSING_EXIT_CODE),
            onProgress = onProgress,
        )
        return pushed.flatMap(::reportOf)
    }

    private fun quietOrProgress(onProgress: ((TransferProgress) -> Unit)?): String =
        PROGRESS.takeIf { onProgress != null } ?: QUIET

    private fun refsOf(output: String): Outcome<List<RemoteRef>, GitFailure> {
        val refs = parseRemoteRefs(output)
        return refs?.let { read -> Outcome.Success(read) } ?: Outcome.Failure(GitFailure.Unreadable)
    }

    private fun reportOf(output: GitOutput): Outcome<PushReport, GitFailure> {
        val report = parsePush(output.output)
        val rejected = report.rejected.map { update -> update.destination }
        if (output.exitCode == 0) return Outcome.Success(report)
        val failure = GitFailure.Rejected(rejected.immutableList()).takeIf { rejected.isNotEmpty() }
        return Outcome.Failure(failure ?: classify(output, PUSH))
    }
}
