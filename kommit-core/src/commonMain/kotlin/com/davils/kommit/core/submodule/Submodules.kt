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

package com.davils.kommit.core.submodule

import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.internal.PATHS
import com.davils.kommit.core.internal.RepositoryCalls
import com.davils.kommit.core.internal.flag
import com.davils.kommit.core.internal.parseGitlinks
import com.davils.kommit.core.internal.parseSubmodules
import com.davils.kommit.core.requirePaths
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap

private const val SUBMODULE: String = "submodule"

/**
 * The submodules of a repository, as `repository.submodules` reaches them.
 *
 * Every operation runs git and returns an [Outcome]; none throws for a failure of git. A submodule is fetched over the
 * transports of [com.davils.kommit.core.GitBuilder.transports] only, with the same hardening as every other command.
 *
 * @since 1.0.0
 */
public class Submodules internal constructor(private val calls: RepositoryCalls) {
    /**
     * Lists the submodules the index records, with the commit and the state of each.
     *
     * @return the submodules, ordered by path, or why git failed.
     * @since 1.0.0
     */
    public suspend fun list(): Outcome<List<Submodule>, GitFailure> {
        val gitlinks = calls.read(listOf("ls-files", "--stage", "-z")) { output -> parseGitlinks(output) }
        return gitlinks.flatMap { paths ->
            calls.read(listOf(SUBMODULE, "status", PATHS)) { output -> parseSubmodules(output, paths) }
        }
    }

    /**
     * Checks out the recorded commit in the submodules, fetching what is missing.
     *
     * @param paths the submodules to update, or every submodule if empty.
     * @param isInitializing whether submodules that are not initialized are initialized first; they are skipped
     * otherwise.
     * @param isRecursive whether the submodules of the submodules are updated as well.
     * @return nothing, or why git failed, such as [GitFailure.AuthenticationFailed].
     * @throws IllegalArgumentException if [paths] holds more than [com.davils.kommit.core.GitLimits.MAX_PATHS] paths or
     * a path that is empty, too long or holds NUL.
     * @since 1.0.0
     */
    public suspend fun update(
        paths: List<String> = emptyList(),
        isInitializing: Boolean = true,
        isRecursive: Boolean = false,
    ): Outcome<Unit, GitFailure> {
        requirePaths(paths, isEmptyAllowed = true)
        val arguments = buildList {
            addAll(listOf(SUBMODULE, "update", "--quiet"))
            addAll(flag("--init", isInitializing))
            addAll(flag("--recursive", isRecursive))
            add(PATHS)
            addAll(paths)
        }
        return calls.change(arguments, isNetwork = true)
    }

    /**
     * Returns the name of the type.
     *
     * @return `Submodules`.
     * @since 1.0.0
     */
    override fun toString(): String = "Submodules"
}
