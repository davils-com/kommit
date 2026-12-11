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

package com.davils.kommit.core.ref

import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.internal.BRANCHES
import com.davils.kommit.core.internal.BRANCH_FORMAT
import com.davils.kommit.core.internal.END_OF_OPTIONS
import com.davils.kommit.core.internal.RepositoryCalls
import com.davils.kommit.core.internal.parseBranches
import com.davils.kore.core.outcome.Outcome

private const val BRANCH: String = "branch"

/**
 * The local branches of a [com.davils.kommit.core.Repository]: listing, creating, deleting and checking them out.
 *
 * It is thread-safe; every operation suspends while git runs.
 *
 * @since 1.0.0
 */
public class Branches internal constructor(private val calls: RepositoryCalls) {
    /**
     * Reads the local branches, sorted by name.
     *
     * @return the branches; empty before the first commit.
     * @since 1.0.0
     */
    public suspend fun list(): Outcome<List<Branch>, GitFailure> =
        calls.read(listOf("for-each-ref", BRANCH_FORMAT, BRANCHES), ::parseBranches)

    /**
     * Creates the branch [name] at [start] without checking it out.
     *
     * @param name the name of the new branch.
     * @param start where it starts, or `null` for `HEAD`.
     * @return nothing, or [GitFailure.AlreadyExists].
     * @since 1.0.0
     */
    public suspend fun create(name: RefName, start: Revision? = null): Outcome<Unit, GitFailure> =
        calls.change(listOf(BRANCH, END_OF_OPTIONS, name.value) + listOfNotNull(start?.value))

    /**
     * Deletes the branch [name].
     *
     * @param name the branch.
     * @param isForced whether it is deleted even if it is not merged.
     * @return nothing, or why it failed, such as [GitFailure.Conflict] for a branch that is not fully merged.
     * @since 1.0.0
     */
    public suspend fun delete(name: RefName, isForced: Boolean = false): Outcome<Unit, GitFailure> {
        val option = "-D".takeIf { isForced } ?: "--delete"
        return calls.change(listOf(BRANCH, option, END_OF_OPTIONS, name.value))
    }

    /**
     * Checks out the branch [name], creating it at `HEAD` first if [isCreating].
     *
     * @param name the branch.
     * @param isCreating whether the branch is new.
     * @return nothing, or why it failed, such as [GitFailure.Conflict] when local changes would be overwritten.
     * @since 1.0.0
     */
    public suspend fun checkout(name: RefName, isCreating: Boolean = false): Outcome<Unit, GitFailure> {
        val target = listOf("--create=$name").takeIf { isCreating } ?: listOf(END_OF_OPTIONS, name.value)
        return calls.change(listOf("switch", "--quiet") + target)
    }

    /**
     * Returns the name of the type.
     *
     * @return `Branches`.
     * @since 1.0.0
     */
    override fun toString(): String = "Branches"
}
