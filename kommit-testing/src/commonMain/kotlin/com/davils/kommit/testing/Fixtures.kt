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

import com.davils.kommit.core.Git
import com.davils.kommit.core.Repository
import com.davils.kommit.core.ref.RefName
import com.davils.kore.core.outcome.getOrElse

/**
 * Creates a repository in [directory] with the branch `main`, the committer of [FixtureBuilder.SIGNATURE] and signing
 * turned off, and then declares its files, commits, branches and tags with [block].
 *
 * ```kotlin
 * val repository = git.fixture(temporaryDirectory) {
 *     file("README.md", "hello")
 *     commit("first")
 *     branch("feature")
 *     tag("v1.0.0")
 * }
 * ```
 *
 * @param directory the absolute path of the repository; it is created if it does not exist.
 * @param isBare whether the repository has no working tree, such as a remote to push to; [block] may then only use
 * [FixtureBuilder.repository].
 * @param block declares the content.
 * @return the repository.
 * @throws IllegalStateException if git fails; the message names the failure.
 * @since 1.0.0
 */
public suspend fun Git.fixture(
    directory: String,
    isBare: Boolean = false,
    block: suspend FixtureBuilder.() -> Unit = {},
): Repository {
    val created = init(directory, isBare = isBare, initialBranch = RefName(FixtureBuilder.MAIN))
    val repository = created.getOrElse { failure -> error("The fixture could not create a repository: $failure") }
    val builder = FixtureBuilder(repository)
    builder.configure()
    builder.block()
    return repository
}
