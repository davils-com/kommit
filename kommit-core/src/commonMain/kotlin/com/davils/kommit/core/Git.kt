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
import com.davils.kommit.core.internal.GitOutput
import com.davils.kommit.core.internal.GitRequest
import com.davils.kommit.core.internal.GitRunner
import com.davils.kommit.core.internal.flag
import com.davils.kommit.core.internal.linesOf
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.ref.RemoteUrl
import com.davils.kommit.core.transfer.CloneOptionsBuilder
import com.davils.kommit.core.transfer.TransferProgress
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.map

private const val TRUE: String = "true"
private const val DIRECTORY_MESSAGE: String =
    "A directory is an absolute path of 1 to ${GitLimits.MAX_PATH_LENGTH} characters without NUL"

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
     * Clones the repository at [url] into [directory], which must not exist or be empty, as the block of
     * [CloneOptionsBuilder] describes.
     *
     * @param url the URL of the repository.
     * @param directory the absolute path of the clone.
     * @param block the options.
     * @return the clone, or why it failed, such as [GitFailure.AuthenticationFailed] or [GitFailure.UnknownRevision]
     * for a repository that does not exist.
     * @throws IllegalArgumentException if [directory] is not an absolute path of at most [GitLimits.MAX_PATH_LENGTH]
     * characters without NUL.
     * @throws com.davils.kore.core.validation.report.ValidationException if the options break a limit.
     * @since 1.0.0
     */
    public suspend fun clone(
        url: RemoteUrl,
        directory: String,
        block: CloneOptionsBuilder.() -> Unit = {},
    ): Outcome<Repository, GitFailure> {
        requireDirectory(directory)
        val builder = CloneOptionsBuilder()
        builder.block()
        val options = builder.build()
        val arguments = buildList {
            add("clone")
            addAll(options.arguments)
            addAll(listOf("--", url.value, directory))
        }
        val request = GitRequest(directory = null, arguments = arguments, isNetwork = true)
        return transferred(request, options.onProgress).flatMap { open(directory) }
    }

    /**
     * Returns the configuration, which never shows the authorization.
     *
     * @return the entry point.
     * @since 1.0.0
     */
    override fun toString(): String = "Git($configuration)"

    private suspend fun repositoryOf(directory: String, lines: List<String>): Outcome<Repository, GitFailure> {
        val gitDirectory = lines.getOrNull(1)
        val isBare = lines.firstOrNull() == TRUE
        if (gitDirectory == null || isBare) return bareOf(gitDirectory)
        val request = GitRequest(directory = directory, arguments = listOf("rev-parse", "--show-toplevel"))
        return runner.run(request).map { output ->
            Repository(root = output.output.trimEnd('\n'), gitDirectory = gitDirectory, isBare = false, runner = runner)
        }
    }

    private fun bareOf(gitDirectory: String?): Outcome<Repository, GitFailure> {
        val repository = gitDirectory?.let { path ->
            Repository(root = path, gitDirectory = path, isBare = true, runner = runner)
        }
        return repository?.let { bare -> Outcome.Success(bare) } ?: Outcome.Failure(GitFailure.Unreadable)
    }

    private suspend fun transferred(
        request: GitRequest,
        onProgress: ((TransferProgress) -> Unit)?,
    ): Outcome<GitOutput, GitFailure> {
        if (onProgress == null) return runner.run(request)
        return runner.stream(request, onProgress = onProgress)
    }

    private fun requireDirectory(directory: String) {
        require(isValidPath(directory) && isAbsolutePath(directory)) { DIRECTORY_MESSAGE }
    }
}
