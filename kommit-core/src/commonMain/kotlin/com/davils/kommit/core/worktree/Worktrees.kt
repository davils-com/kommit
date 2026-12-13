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

package com.davils.kommit.core.worktree

import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.GitLimits
import com.davils.kommit.core.internal.PATHS
import com.davils.kommit.core.internal.RepositoryCalls
import com.davils.kommit.core.internal.flag
import com.davils.kommit.core.internal.parseWorktrees
import com.davils.kommit.core.isAbsolutePath
import com.davils.kommit.core.isValidPath
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.ref.Revision
import com.davils.kore.core.outcome.Outcome

private const val WORKTREE: String = "worktree"
private const val PATH_MESSAGE: String =
    "A worktree path is absolute, of 1 to ${GitLimits.MAX_PATH_LENGTH} characters without NUL"
private const val START_MESSAGE: String = "A start applies to a new branch or a detached worktree only"

/**
 * The working trees of a repository, as `repository.worktrees` reaches them: the main one and the linked ones that
 * share its history.
 *
 * Every operation runs git and returns an [Outcome]; none throws for a failure of git. An argument that breaks a limit
 * throws [IllegalArgumentException] before git starts.
 *
 * @since 1.0.0
 */
public class Worktrees internal constructor(private val calls: RepositoryCalls) {
    /**
     * Lists the working trees, the main one first.
     *
     * @return the working trees, or why git failed.
     * @since 1.0.0
     */
    public suspend fun list(): Outcome<List<Worktree>, GitFailure> =
        calls.read(listOf(WORKTREE, "list", "--porcelain", "-z"), ::parseWorktrees)

    /**
     * Adds a linked working tree at [path].
     *
     * Without [branch] the working tree has a detached head at [start], or at the current commit. With [branch] and
     * [isCreatingBranch] the branch is created at [start], or at the current commit; with [branch] alone the existing
     * branch is checked out, which git refuses if another working tree has it.
     *
     * @param path the absolute path of the new working tree, which must not exist or be empty.
     * @param branch the branch to check out, or `null` for a detached head.
     * @param isCreatingBranch whether [branch] is created.
     * @param start where a new branch or a detached head starts, or `null` for the current commit.
     * @return nothing, or why git failed, such as [GitFailure.AlreadyExists] or [GitFailure.UnknownRevision].
     * @throws IllegalArgumentException if [path] is not an absolute path of at most [GitLimits.MAX_PATH_LENGTH]
     * characters without NUL, [isCreatingBranch] is set without [branch], or [start] is given for an existing branch.
     * @since 1.0.0
     */
    public suspend fun add(
        path: String,
        branch: RefName? = null,
        isCreatingBranch: Boolean = false,
        start: Revision? = null,
    ): Outcome<Unit, GitFailure> {
        requirePath(path)
        val isExisting = branch != null && !isCreatingBranch
        require(branch != null || !isCreatingBranch) { "A new branch needs a name" }
        require(!isExisting || start == null) { START_MESSAGE }
        val arguments = buildList {
            addAll(listOf(WORKTREE, "add", "--quiet"))
            addAll(flag("--detach", branch == null))
            addAll(listOfNotNull(branch.takeIf { isCreatingBranch }?.let { name -> "-b$name" }))
            addAll(listOf(PATHS, path))
            addAll(listOfNotNull(branch.takeIf { isExisting }?.value, start?.value))
        }
        return calls.change(arguments)
    }

    /**
     * Removes the linked working tree at [path] and its directory.
     *
     * @param path the absolute path of the working tree.
     * @param isForced whether a working tree with changes or untracked files is removed all the same; they are lost.
     * @return nothing, or why git failed, such as a [GitFailure.Failed] for a working tree with changes.
     * @throws IllegalArgumentException if [path] is not an absolute path of at most [GitLimits.MAX_PATH_LENGTH]
     * characters without NUL.
     * @since 1.0.0
     */
    public suspend fun remove(path: String, isForced: Boolean = false): Outcome<Unit, GitFailure> {
        requirePath(path)
        val arguments = buildList {
            addAll(listOf(WORKTREE, "remove"))
            addAll(flag("--force", isForced))
            addAll(listOf(PATHS, path))
        }
        return calls.change(arguments)
    }

    /**
     * Removes what git keeps of working trees whose directories are gone.
     *
     * @return nothing, or why git failed.
     * @since 1.0.0
     */
    public suspend fun prune(): Outcome<Unit, GitFailure> = calls.change(listOf(WORKTREE, "prune"))

    /**
     * Returns the name of the type.
     *
     * @return `Worktrees`.
     * @since 1.0.0
     */
    override fun toString(): String = "Worktrees"

    private fun requirePath(path: String) {
        require(isValidPath(path) && isAbsolutePath(path)) { PATH_MESSAGE }
    }
}
