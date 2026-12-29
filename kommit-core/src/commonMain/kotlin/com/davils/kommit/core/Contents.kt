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

import com.davils.kommit.core.internal.END_OF_OPTIONS
import com.davils.kommit.core.internal.RepositoryCalls
import com.davils.kommit.core.ref.Revision
import com.davils.kore.core.failure.isolated
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap
import com.davils.kore.core.outcome.map
import kotlinx.io.bytestring.ByteString

private const val SEPARATOR: Char = ':'

/**
 * The files of a [Repository] as git stores them in its commits and its index, read without touching the working
 * tree.
 *
 * It is thread-safe; every operation suspends while git runs. A file is bounded by `GitBuilder.outputLimit`.
 *
 * @since 1.0.0
 */
public class Contents internal constructor(private val calls: RepositoryCalls) {
    /**
     * Reads the file [path] of [revision] byte for byte.
     *
     * @param revision the commit, such as `HEAD`, or a tree.
     * @param path the file, relative to the root.
     * @return the bytes, or [GitFailure.UnknownRevision] for a revision or path that does not exist, or a path that is
     * not a file.
     * @throws IllegalArgumentException if [path] breaks its limits.
     * @since 1.0.0
     */
    public suspend fun read(revision: Revision, path: String): Outcome<ByteString, GitFailure> {
        requirePaths(listOf(path))
        return calls.bytes(listOf("cat-file", "blob", END_OF_OPTIONS, objectOf(revision, path)))
    }

    /**
     * Reads the file [path] of [revision] as UTF-8 text.
     *
     * @param revision the commit, such as `HEAD`, or a tree.
     * @param path the file, relative to the root.
     * @return the text, [GitFailure.Unreadable] for bytes that are not valid UTF-8, or the failures of [read].
     * @throws IllegalArgumentException if [path] breaks its limits.
     * @since 1.0.0
     */
    public suspend fun readText(revision: Revision, path: String): Outcome<String, GitFailure> =
        read(revision, path).flatMap(::textOf)

    /**
     * Tells whether [revision] has a file or directory at [path].
     *
     * @param revision the commit, such as `HEAD`, or a tree.
     * @param path the path, relative to the root.
     * @return the answer; `false` also for a revision that does not exist.
     * @throws IllegalArgumentException if [path] breaks its limits.
     * @since 1.0.0
     */
    public suspend fun exists(revision: Revision, path: String): Outcome<Boolean, GitFailure> {
        requirePaths(listOf(path))
        return calls.resolved(objectOf(revision, path)).map { id -> id != null }
    }

    /**
     * Returns the name of the type.
     *
     * @return `Contents`.
     * @since 1.0.0
     */
    override fun toString(): String = "Contents"

    private fun objectOf(revision: Revision, path: String): String = "${revision.value}$SEPARATOR$path"

    private fun textOf(bytes: ByteString): Outcome<String, GitFailure> {
        val text = isolated { bytes.toByteArray().decodeToString(throwOnInvalidSequence = true) }.getOrNull()
        return text?.let { read -> Outcome.Success(read) } ?: Outcome.Failure(GitFailure.Unreadable)
    }
}
