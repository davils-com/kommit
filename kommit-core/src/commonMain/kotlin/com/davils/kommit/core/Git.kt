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

import com.davils.knot.process.ProcessLauncher
import com.davils.kommit.core.internal.GitRequest
import com.davils.kommit.core.internal.GitRunner
import com.davils.kommit.core.internal.flag
import com.davils.kommit.core.internal.linesOf
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.ref.RemoteUrl
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.map

private const val TRUE: String = "true"
private const val DIRECTORY_MESSAGE: String =
    "A directory is an absolute path of 1 to ${GitLimits.MAX_PATH_LENGTH} characters without NUL"
private const val DEPTH_MESSAGE: String = "A depth lies between 1 and ${GitLimits.MAX_DEPTH}"

/**
 * The entry point of kommit, which [git] creates: it reads the version of git and opens, creates and clones
 * repositories.
 *
 * It is thread-safe; every operation suspends while git runs.
 *
 * @property configuration how git runs.
 * @since 1.0.0
 */
public class Git internal constructor(public val configuration: GitConfiguration, launcher: ProcessLauncher) {
    private val runner: GitRunner = GitRunner(configuration, launcher)

    /**
     * Reads the version of git.
     *
     * @return the version, or why it could not be read, such as [GitFailure.NotStarted] when git is not installed.
     * @since 1.0.0
     */
    public suspend fun version(): Outcome<GitVersion, GitFailure> = runner.version()

    /**
     * Opens the repository that [directory] lies in.
     *
     * @param directory an absolute path inside the working tree of a repository, or of a bare repository.
     * @return the repository, rooted at the top of its working tree, or [GitFailure.NotARepository].
     * @throws IllegalArgumentException if [directory] is not an absolute path of at most [GitLimits.MAX_PATH_LENGTH]
     * characters without NUL.
     * @since 1.0.0
     */
    public suspend fun open(directory: String): Outcome<Repository, GitFailure> {
        requireDirectory(directory)
        val arguments = listOf("rev-parse", "--is-bare-repository", "--absolute-git-dir")
        val request = GitRequest(directory = directory, arguments = arguments)
        return runner.run(request).flatMap { output -> repositoryOf(directory, linesOf(output.output)) }
    }

    /**
     * Creates an empty repository in [directory], creating the directory if it does not exist.
     *
     * @param directory the absolute path of the repository.
     * @param isBare whether the repository has no working tree, such as one that others push to.
     * @param initialBranch the name of the first branch, or `null` for the default of git.
     * @return the repository.
     * @throws IllegalArgumentException if [directory] is not an absolute path of at most [GitLimits.MAX_PATH_LENGTH]
     * characters without NUL.
     * @since 1.0.0
     */
    public suspend fun init(
        directory: String,
        isBare: Boolean = false,
        initialBranch: RefName? = null,
    ): Outcome<Repository, GitFailure> {
        requireDirectory(directory)
        val branch = listOfNotNull(initialBranch?.let { name -> "--initial-branch=$name" })
        val arguments = buildList {
            addAll(listOf("init", "--quiet"))
            addAll(flag("--bare", isBare))
            addAll(branch)
            addAll(listOf("--", directory))
        }
        return runner.run(GitRequest(directory = null, arguments = arguments)).flatMap { open(directory) }
    }

    /**
     * Clones the repository at [url] into [directory], which must not exist or be empty.
     *
     * @param url the URL of the repository.
     * @param directory the absolute path of the clone.
     * @param branch the branch to check out, or `null` for the default branch of the remote.
     * @param depth how many commits of history to fetch, or `null` for all of it.
     * @param isBare whether the clone has no working tree.
     * @return the clone, or why it failed, such as [GitFailure.AuthenticationFailed] or [GitFailure.UnknownRevision]
     * for a repository that does not exist.
     * @throws IllegalArgumentException if [directory] is not an absolute path of at most [GitLimits.MAX_PATH_LENGTH]
     * characters without NUL, or [depth] lies outside 1 to [GitLimits.MAX_DEPTH].
     * @since 1.0.0
     */
    public suspend fun clone(
        url: RemoteUrl,
        directory: String,
        branch: RefName? = null,
        depth: Int? = null,
        isBare: Boolean = false,
    ): Outcome<Repository, GitFailure> {
        requireDirectory(directory)
        require(depth == null || depth in 1..GitLimits.MAX_DEPTH) { DEPTH_MESSAGE }
        val options = listOfNotNull(branch?.let { name -> "--branch=$name" }, depth?.let { count -> "--depth=$count" })
        val arguments = buildList {
            addAll(listOf("clone", "--quiet"))
            addAll(flag("--bare", isBare))
            addAll(options)
            addAll(listOf("--", url.value, directory))
        }
        val request = GitRequest(directory = null, arguments = arguments, isNetwork = true)
        return runner.run(request).flatMap { open(directory) }
    }

    /**
     * Returns the configuration, which never shows the authorization.
     *
     * @return the entry point.
     * @since 1.0.0
     */
    override fun toString(): String = "Git($configuration)"

    private suspend fun repositoryOf(directory: String, lines: List<String>): Outcome<Repository, GitFailure> {
        val bareRoot = lines.getOrNull(1).takeIf { lines.firstOrNull() == TRUE }
        if (bareRoot != null) return Outcome.Success(Repository(root = bareRoot, isBare = true, runner = runner))
        val request = GitRequest(directory = directory, arguments = listOf("rev-parse", "--show-toplevel"))
        return runner.run(request).map { output ->
            Repository(root = output.output.trimEnd('\n'), isBare = false, runner = runner)
        }
    }

    private fun requireDirectory(directory: String) {
        require(isValidPath(directory) && isAbsolutePath(directory)) { DIRECTORY_MESSAGE }
    }
}
