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

package com.davils.kommit.testing

import com.davils.kommit.core.ConfigKey
import com.davils.kommit.core.GitFailure
import com.davils.kommit.core.Repository
import com.davils.kommit.core.history.Signature
import com.davils.kommit.core.merge.MergeMode
import com.davils.kommit.core.merge.MergeResult
import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.ref.RemoteName
import com.davils.kommit.core.ref.RemoteUrl
import com.davils.kommit.core.ref.Revision
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.getOrElse
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.writeString

/**
 * Declares the content of a repository for [fixture]: files, commits, branches, tags, merges, conflicts, remotes
 * and stash entries. Every step fails the test at
 * once with an [IllegalStateException] when git fails.
 *
 * @property repository the repository the fixture builds.
 * @since 1.0.0
 */
@DavilsDsl
public class FixtureBuilder internal constructor(public val repository: Repository) {
    /**
     * Writes [text] as UTF-8 to the file [path] of the working tree, creating its directories.
     *
     * @param path the path, relative to the root of the working tree.
     * @param text the content.
     * @return the absolute path of the file.
     * @since 1.0.0
     */
    public fun file(path: String, text: String): Path {
        val file = Path(repository.root, path)
        listOfNotNull(file.parent).forEach(SystemFileSystem::createDirectories)
        val sink = SystemFileSystem.sink(file).buffered()
        sink.use { buffered -> buffered.writeString(text) }
        return file
    }

    /**
     * Stages every change and commits it as [SIGNATURE], also when nothing changed.
     *
     * @param message the message.
     * @return the id of the commit.
     * @since 1.0.0
     */
    public suspend fun commit(message: String): ObjectId {
        checked(repository.addAll())
        return checked(repository.commit(message = message, author = SIGNATURE, isEmptyAllowed = true))
    }

    /**
     * Creates the branch [name] at `HEAD` without checking it out.
     *
     * @param name the name.
     * @since 1.0.0
     */
    public suspend fun branch(name: String) {
        checked(repository.branches.create(RefName(name)))
    }

    /**
     * Creates the lightweight tag [name] at `HEAD`.
     *
     * @param name the name.
     * @since 1.0.0
     */
    public suspend fun tag(name: String) {
        checked(repository.tags.create(RefName(name)))
    }

    /**
     * Checks out the branch [name], creating it at `HEAD` first when [isCreating].
     *
     * @param name the name of the branch.
     * @param isCreating whether the branch is created.
     * @throws IllegalStateException if git fails.
     * @since 1.0.0
     */
    public suspend fun checkout(name: String, isCreating: Boolean = false) {
        checked(repository.branches.checkout(RefName(name), isCreating = isCreating))
    }

    /**
     * Creates the annotated tag [name] at `HEAD`, recorded for the identity of the fixture.
     *
     * @param name the name.
     * @param message the message of the tag.
     * @throws IllegalStateException if git fails.
     * @since 1.0.0
     */
    public suspend fun annotatedTag(name: String, message: String) {
        checked(repository.tags.create(RefName(name), message = message))
    }

    /**
     * Merges the branch [name] into the current branch with a merge commit, also where a fast-forward would do.
     *
     * @param name the name of the branch.
     * @return the merge commit.
     * @throws IllegalStateException if git fails or the merge stops at a conflict.
     * @since 1.0.0
     */
    public suspend fun merge(name: String): ObjectId {
        val merged = checked(repository.merge(Revision(name), mode = MergeMode.NoFastForward))
        check(merged is MergeResult.Merged) { "The merge of the fixture did not make a merge commit: $merged" }
        return merged.head
    }

    /**
     * Leaves the repository in a real merge conflict on [path]: the current branch commits [ours], the new branch
     * [branch], started at the same commit, commits [theirs], and merging it into the current branch stops.
     *
     * The repository stays in the merge, as `repository.operations` reports it, until the test resolves or aborts it.
     *
     * @param path the path of the conflicting file.
     * @param ours the content on the current branch.
     * @param theirs the content on [branch].
     * @param branch the name of the branch with [theirs].
     * @return the paths git reports as conflicted.
     * @throws IllegalStateException if git fails, there is no current branch, or the merge does not conflict.
     * @since 1.0.0
     */
    public suspend fun conflict(path: String, ours: String, theirs: String, branch: String = THEIRS): List<String> {
        val current = checkNotNull(checked(repository.branches.current())) { "A conflict needs a current branch" }
        checkout(branch, isCreating = true)
        file(path = path, text = theirs)
        commit(theirs)
        checkout(current.value)
        file(path = path, text = ours)
        commit(ours)
        val merged = checked(repository.merge(Revision(branch), mode = MergeMode.NoFastForward))
        check(merged is MergeResult.Conflicted) { "The merge of the fixture did not conflict: $merged" }
        return merged.paths
    }

    /**
     * Adds the remote [name] with [url].
     *
     * @param name the name of the remote.
     * @param url the URL, such as the root of another fixture.
     * @throws IllegalStateException if git fails.
     * @since 1.0.0
     */
    public suspend fun remote(name: String, url: String) {
        checked(repository.remotes.add(RemoteName(name), RemoteUrl(url)))
    }

    /**
     * Stashes the changes of the working tree and the index, the untracked files included, with [message].
     *
     * @param message the message of the stash entry.
     * @return the commit of the stash entry.
     * @throws IllegalStateException if git fails or there is nothing to stash.
     * @since 1.0.0
     */
    public suspend fun stash(message: String): ObjectId {
        val pushed = checked(repository.stashes.push(message = message, isIncludingUntracked = true))
        return checkNotNull(pushed) { "The fixture had nothing to stash" }
    }

    internal suspend fun configure() {
        settings.forEach { [key, value] -> checked(repository.config.set(ConfigKey(key), value)) }
    }

    /**
     * Returns the repository.
     *
     * @return the builder.
     * @since 1.0.0
     */
    override fun toString(): String = "FixtureBuilder($repository)"

    /**
     * The constants of a fixture.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * The name of the first branch of a fixture.
         *
         * @since 1.0.0
         */
        public const val MAIN: String = "main"

        /**
         * The default name of the branch with the other side of a [conflict].
         *
         * @since 1.0.0
         */
        public const val THEIRS: String = "theirs"

        /**
         * Who the commits of a fixture are recorded for.
         *
         * @since 1.0.0
         */
        public val SIGNATURE: Signature = Signature(name = "Kommit Test", email = "test@kommit.invalid")

        private val settings: List<Pair<String, String>> = listOf(
            "user.name" to SIGNATURE.name,
            "user.email" to SIGNATURE.email,
            "commit.gpgsign" to "false",
            "tag.gpgsign" to "false",
        )

        private fun <T> checked(outcome: Outcome<T, GitFailure>): T =
            outcome.getOrElse { failure -> error("A step of the fixture failed: $failure") }
    }
}
