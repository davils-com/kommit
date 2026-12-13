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
import com.davils.kommit.core.PullStrategy
import com.davils.kommit.core.internal.END_OF_OPTIONS
import com.davils.kommit.core.internal.GitOutput
import com.davils.kommit.core.internal.MISSING_EXIT_CODE
import com.davils.kommit.core.internal.RepositoryCalls
import com.davils.kommit.core.internal.flag
import com.davils.kommit.core.internal.parsePush
import com.davils.kommit.core.internal.parseRemotes
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.map

private const val REMOTE: String = "remote"
private const val QUIET: String = "--quiet"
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
public class Remotes internal constructor(private val calls: RepositoryCalls) {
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
     * @return nothing, or why it failed, such as [GitFailure.AuthenticationFailed].
     * @since 1.0.0
     */
    public suspend fun fetch(remote: RemoteName? = null, isPruning: Boolean = false): Outcome<Unit, GitFailure> {
        val arguments = buildList {
            addAll(listOf("fetch", QUIET))
            addAll(flag("--prune", isPruning))
            addAll(listOfNotNull(remote?.value))
        }
        return calls.change(arguments, isNetwork = true)
    }

    /**
     * Fetches from [remote] and joins [branch] of it into the current branch as [strategy] says.
     *
     * @param remote the remote, or `null` for the upstream of the current branch.
     * @param branch the branch of the remote, or `null` for the upstream of the current branch; only used with
     * [remote].
     * @param strategy how the branches are joined; only a fast-forward by default.
     * @return nothing, or why it failed, such as [GitFailure.Conflict].
     * @since 1.0.0
     */
    public suspend fun pull(
        remote: RemoteName? = null,
        branch: RefName? = null,
        strategy: PullStrategy = PullStrategy.FastForwardOnly,
    ): Outcome<Unit, GitFailure> {
        val option = when (strategy) {
            PullStrategy.FastForwardOnly -> "--ff-only"
            PullStrategy.Merge -> "--no-rebase"
            PullStrategy.Rebase -> "--rebase"
        }
        val target = listOfNotNull(remote?.value, branch?.value.takeIf { remote != null })
        return calls.change(listOf("pull", QUIET, option) + target, isNetwork = true)
    }

    /**
     * Pushes [branch] to [remote] and reports what happened to every ref of the remote.
     *
     * @param remote the remote.
     * @param branch the branch to push, or `null` for what git pushes by default.
     * @param isForcedWithLease whether the remote branch is overwritten as long as it is where it was last fetched.
     * @param isSettingUpstream whether [branch] tracks the remote branch afterwards.
     * @return the report, or [GitFailure.Rejected] with the refs the remote rejected.
     * @since 1.0.0
     */
    public suspend fun push(
        remote: RemoteName,
        branch: RefName? = null,
        isForcedWithLease: Boolean = false,
        isSettingUpstream: Boolean = false,
    ): Outcome<PushReport, GitFailure> {
        val arguments = buildList {
            addAll(listOf("push", "--porcelain"))
            addAll(flag("--force-with-lease", isForcedWithLease))
            addAll(flag("--set-upstream", isSettingUpstream))
            add(remote.value)
            addAll(listOfNotNull(branch?.value))
        }
        val pushed = calls.run(arguments, isNetwork = true, accepted = setOf(MISSING_EXIT_CODE))
        return pushed.flatMap(::reportOf)
    }

    /**
     * Returns the name of the type.
     *
     * @return `Remotes`.
     * @since 1.0.0
     */
    override fun toString(): String = "Remotes"

    private fun reportOf(output: GitOutput): Outcome<PushReport, GitFailure> {
        val report = parsePush(output.output)
        val rejected = report.rejected.map { update -> update.destination }
        if (output.exitCode == 0) return Outcome.Success(report)
        return Outcome.Failure(GitFailure.Rejected(rejected.immutableList()))
    }
}
