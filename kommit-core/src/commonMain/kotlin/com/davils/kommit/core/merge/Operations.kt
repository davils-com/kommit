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

package com.davils.kommit.core.merge

import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.internal.Joining
import com.davils.kommit.core.internal.OPERATION_HEADS
import com.davils.kommit.core.internal.RepositoryCalls
import com.davils.kommit.core.internal.parseOperations
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem

private val rebaseDirectories: List<String> = listOf("rebase-merge", "rebase-apply")
private val commands: Map<RepositoryOperation, String> = mapOf(
    RepositoryOperation.Merging to "merge",
    RepositoryOperation.Rebasing to "rebase",
    RepositoryOperation.CherryPicking to "cherry-pick",
    RepositoryOperation.Reverting to "revert",
)

/**
 * The operation a [com.davils.kommit.core.Repository] is in the middle of, mostly after a [MergeResult.Conflicted]:
 * reading it, resuming it once the conflicts are resolved and staged, skipping a step or aborting it.
 *
 * It is thread-safe; every operation suspends while git runs. Reading the state looks at files in the git directory
 * of the repository on the dispatcher of the caller.
 *
 * @since 1.0.0
 */
public class Operations internal constructor(
    private val calls: RepositoryCalls,
    private val joining: Joining,
    private val gitDirectory: String,
) {
    /**
     * Reads the operation that is in progress.
     *
     * @return the operation, or `null` when none is.
     * @since 1.0.0
     */
    public suspend fun current(): Outcome<RepositoryOperation?, GitFailure> {
        val heads = calls.run(listOf("cat-file", "--batch-check=%(objectname)"), input = OPERATION_HEADS)
        return heads.flatMap { output -> currentOf(parseOperations(output.output)) }
    }

    /**
     * Aborts the operation in progress and returns the repository to where it was before it started.
     *
     * @return nothing, or [GitFailure.NoOperationInProgress].
     * @since 1.0.0
     */
    public suspend fun abort(): Outcome<Unit, GitFailure> = current().flatMap { operation ->
        val command = operation?.let(commands::get)
        command?.let { name -> calls.change(listOf(name, "--abort")) } ?: none()
    }

    /**
     * Resumes the operation in progress once every conflict is resolved and staged: it commits the merge, or goes on
     * with the next commit of the rebase, cherry-pick or revert, which may conflict again.
     *
     * @return what the operation did, or [GitFailure.NoOperationInProgress]; [GitFailure.Conflict] while a conflict
     * is not resolved.
     * @since 1.0.0
     */
    public suspend fun resume(): Outcome<MergeResult, GitFailure> = current().flatMap { operation ->
        val command = operation?.let(commands::get)
        command?.let { name -> joining.join(listOf(name, "--continue")) } ?: none()
    }

    /**
     * Skips the commit the rebase, cherry-pick or revert stopped at and goes on with the next one.
     *
     * @return what the operation did, or [GitFailure.NoOperationInProgress]; a merge has no commit to skip.
     * @since 1.0.0
     */
    public suspend fun skip(): Outcome<MergeResult, GitFailure> = current().flatMap { operation ->
        val command = operation?.takeIf { current -> current != RepositoryOperation.Merging }?.let(commands::get)
        command?.let { name -> joining.join(listOf(name, "--skip")) } ?: none()
    }

    /**
     * Returns the name of the type.
     *
     * @return `Operations`.
     * @since 1.0.0
     */
    override fun toString(): String = "Operations"

    private fun currentOf(operations: List<RepositoryOperation>?): Outcome<RepositoryOperation?, GitFailure> {
        if (operations == null) return Outcome.Failure(GitFailure.Unreadable)
        val isRebasing = rebaseDirectories.any { name -> SystemFileSystem.exists(Path(gitDirectory, name)) }
        val rebasing = RepositoryOperation.Rebasing.takeIf { isRebasing }
        return Outcome.Success(rebasing ?: operations.firstOrNull())
    }

    private fun <T> none(): Outcome<T, GitFailure> = Outcome.Failure(GitFailure.NoOperationInProgress)
}
