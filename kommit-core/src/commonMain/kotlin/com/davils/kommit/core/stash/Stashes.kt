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

package com.davils.kommit.core.stash

import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.internal.END_OF_OPTIONS
import com.davils.kommit.core.internal.GitOutput
import com.davils.kommit.core.internal.Joining
import com.davils.kommit.core.internal.NEWLINE
import com.davils.kommit.core.internal.RepositoryCalls
import com.davils.kommit.core.internal.STASH_COMMIT_FORMAT
import com.davils.kommit.core.internal.STASH_LIST_FORMAT
import com.davils.kommit.core.internal.StashCommit
import com.davils.kommit.core.internal.flag
import com.davils.kommit.core.internal.parseStashCommit
import com.davils.kommit.core.internal.parseStashes
import com.davils.kommit.core.merge.MergeResult
import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.requireMessage
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.map

private const val STASH: String = "stash"
private const val QUIET: String = "--quiet"
private const val STASH_REF: String = "refs/stash"
private const val PARENT: String = "-p"
private const val NOTHING_SAVED: String = "No local changes to save"
private val previous: StashIndex = StashIndex(1)

/**
 * The stash of a [com.davils.kommit.core.Repository]: saving the changes of the working tree aside, listing,
 * applying and dropping them.
 *
 * A message reaches git through its standard input, never as an argument, so other users of the machine cannot read
 * it from the list of processes: kommit saves the entry with the default message of git and then gives its commit the
 * message. `git stash list` on the command line shows `Created via "git stash store".` for such an entry; [list]
 * shows the message.
 *
 * It is thread-safe; every operation suspends while git runs. Two operations on the stash at the same time can
 * interleave, as they can with git itself.
 *
 * @since 1.0.0
 */
public class Stashes internal constructor(private val calls: RepositoryCalls, private val joining: Joining) {
    /**
     * Saves the changes of the working tree and the index as a new entry and resets both to `HEAD`.
     *
     * @param message the message of the entry, or `null` for the default of git.
     * @param isIncludingUntracked whether untracked files are saved and removed, too.
     * @param isKeepingIndex whether the staged changes stay in the index and the working tree.
     * @return the commit of the new entry, or `null` when there was nothing to save.
     * @throws IllegalArgumentException if [message] is empty, too long or holds NUL.
     * @since 1.0.0
     */
    public suspend fun push(
        message: String? = null,
        isIncludingUntracked: Boolean = false,
        isKeepingIndex: Boolean = false,
    ): Outcome<ObjectId?, GitFailure> {
        message?.let(::requireMessage)
        val arguments = buildList {
            addAll(listOf(STASH, "push"))
            addAll(flag("--include-untracked", isIncludingUntracked))
            addAll(flag("--keep-index", isKeepingIndex))
        }
        val pushed = calls.run(arguments)
        return pushed.flatMap { output -> savedOf(output) }.flatMap { saved -> namedOrNull(saved, message) }
    }

    /**
     * Reads the entries, the newest first.
     *
     * @return the entries; empty when the stash is empty.
     * @since 1.0.0
     */
    public suspend fun list(): Outcome<List<StashEntry>, GitFailure> =
        calls.read(listOf(STASH, "list", "-z", STASH_LIST_FORMAT), ::parseStashes)

    /**
     * Applies the entry [index] to the working tree and keeps it on the stash.
     *
     * @param index the entry; the newest by default.
     * @param isRestoringIndex whether the staged changes of the entry are staged again.
     * @return [MergeResult.Applied], [MergeResult.Conflicted] when the entry conflicts with the working tree, or why
     * it failed, such as [GitFailure.Conflict] for local changes it would overwrite or [GitFailure.UnknownRevision].
     * @since 1.0.0
     */
    public suspend fun apply(
        index: StashIndex = StashIndex.NEWEST,
        isRestoringIndex: Boolean = false,
    ): Outcome<MergeResult, GitFailure> = joining.apply(restoring("apply", index, isRestoringIndex))

    /**
     * Applies the entry [index] to the working tree and drops it; an entry that conflicts is kept.
     *
     * @param index the entry; the newest by default.
     * @param isRestoringIndex whether the staged changes of the entry are staged again.
     * @return [MergeResult.Applied], [MergeResult.Conflicted] when the entry conflicts with the working tree and is
     * kept, or why it failed, such as [GitFailure.Conflict] for local changes it would overwrite or
     * [GitFailure.UnknownRevision].
     * @since 1.0.0
     */
    public suspend fun pop(
        index: StashIndex = StashIndex.NEWEST,
        isRestoringIndex: Boolean = false,
    ): Outcome<MergeResult, GitFailure> = joining.apply(restoring("pop", index, isRestoringIndex))

    /**
     * Drops the entry [index] without applying it.
     *
     * @param index the entry; the newest by default.
     * @return nothing, or [GitFailure.UnknownRevision] when there is no such entry.
     * @since 1.0.0
     */
    public suspend fun drop(index: StashIndex = StashIndex.NEWEST): Outcome<Unit, GitFailure> =
        calls.change(listOf(STASH, "drop", QUIET, END_OF_OPTIONS, index.reference))

    /**
     * Drops every entry.
     *
     * @return nothing.
     * @since 1.0.0
     */
    public suspend fun clear(): Outcome<Unit, GitFailure> = calls.change(listOf(STASH, "clear"))

    /**
     * Returns the name of the type.
     *
     * @return `Stashes`.
     * @since 1.0.0
     */
    override fun toString(): String = "Stashes"

    private fun restoring(action: String, index: StashIndex, isRestoringIndex: Boolean): List<String> = buildList {
        addAll(listOf(STASH, action, QUIET))
        addAll(flag("--index", isRestoringIndex))
        add(END_OF_OPTIONS)
        add(index.reference)
    }

    private suspend fun savedOf(output: GitOutput): Outcome<ObjectId?, GitFailure> {
        if (NOTHING_SAVED in output.output) return Outcome.Success(null)
        return calls.resolved(STASH_REF)
    }

    private suspend fun namedOrNull(saved: ObjectId?, message: String?): Outcome<ObjectId?, GitFailure> {
        if (saved == null || message == null) return Outcome.Success(saved)
        val arguments = listOf("log", "-1", "--date=raw", STASH_COMMIT_FORMAT, END_OF_OPTIONS, saved.value)
        return calls.read(arguments, ::parseStashCommit).flatMap { commit -> renamed(commit, message) }
    }

    private suspend fun renamed(commit: StashCommit, message: String): Outcome<ObjectId?, GitFailure> {
        val arguments = buildList {
            addAll(listOf("commit-tree", commit.tree.value))
            commit.parents.forEach { parent -> addAll(listOf(PARENT, parent.value)) }
            addAll(listOf("-F", "-"))
        }
        val written = calls.run(arguments, input = message, variables = commit.identity)
        return written.flatMap { output -> stored(ObjectId.parseOrNull(output.output.trimEnd(NEWLINE))) }
    }

    private suspend fun stored(renamed: ObjectId?): Outcome<ObjectId?, GitFailure> {
        if (renamed == null) return Outcome.Failure(GitFailure.Unreadable)
        val store = calls.change(listOf(STASH, "store", QUIET, renamed.value))
        return store.flatMap { drop(previous) }.map { renamed }
    }
}
