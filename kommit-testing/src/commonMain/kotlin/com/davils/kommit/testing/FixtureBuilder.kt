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
import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.ref.RefName
import com.davils.kore.core.annotation.DavilsDsl
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.getOrElse
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.writeString

/**
 * Declares the content of a repository for [fixture]: files, commits, branches and tags. Every step fails the test at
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
