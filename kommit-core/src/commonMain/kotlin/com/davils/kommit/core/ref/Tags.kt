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
import com.davils.kommit.core.internal.END_OF_OPTIONS
import com.davils.kommit.core.internal.RepositoryCalls
import com.davils.kommit.core.internal.TAGS
import com.davils.kommit.core.internal.TAG_FORMAT
import com.davils.kommit.core.internal.TAG_MESSAGE_FORMAT
import com.davils.kommit.core.internal.parseTagMessage
import com.davils.kommit.core.internal.parseTags
import com.davils.kommit.core.requireMessage
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.flatMap

private const val TAG: String = "tag"
private const val NO_SUCH_TAG: String = "no such tag"
private val annotation: List<String> = listOf("--annotate", "--file=-")

/**
 * The tags of a [com.davils.kommit.core.Repository]: listing, creating and deleting them.
 *
 * It is thread-safe; every operation suspends while git runs.
 *
 * @since 1.0.0
 */
public class Tags internal constructor(private val calls: RepositoryCalls) {
    /**
     * Reads the tags, sorted by name.
     *
     * @return the tags.
     * @since 1.0.0
     */
    public suspend fun list(): Outcome<List<Tag>, GitFailure> =
        calls.read(listOf("for-each-ref", TAG_FORMAT, TAGS), ::parseTags)

    /**
     * Creates the tag [name] at [target]: an annotated tag with [message], or a lightweight one without.
     *
     * @param name the name of the tag.
     * @param target what the tag points to, or `null` for `HEAD`.
     * @param message the message of an annotated tag, or `null`. It reaches git through its standard input.
     * @return nothing, or [GitFailure.AlreadyExists].
     * @throws IllegalArgumentException if [message] is empty, longer than
     * [com.davils.kommit.core.GitLimits.MAX_MESSAGE_LENGTH] or holds NUL.
     * @since 1.0.0
     */
    public suspend fun create(
        name: RefName,
        target: Revision? = null,
        message: String? = null,
    ): Outcome<Unit, GitFailure> {
        message?.let(::requireMessage)
        val options = annotation.takeIf { message != null }.orEmpty()
        val arguments = buildList {
            add(TAG)
            addAll(options)
            add(END_OF_OPTIONS)
            add(name.value)
            addAll(listOfNotNull(target?.value))
        }
        return calls.change(arguments, input = message)
    }

    /**
     * Deletes the tag [name].
     *
     * @param name the tag.
     * @return nothing, or [GitFailure.UnknownRevision].
     * @since 1.0.0
     */
    public suspend fun delete(name: RefName): Outcome<Unit, GitFailure> =
        calls.change(listOf(TAG, "--delete", END_OF_OPTIONS, name.value))

    /**
     * Reads the message of the tag [name], without a signature.
     *
     * @param name the tag.
     * @return the message, `null` for a lightweight tag, or [GitFailure.UnknownRevision] for a tag that does not exist.
     * @since 1.0.0
     */
    public suspend fun message(name: RefName): Outcome<String?, GitFailure> {
        val read = calls.run(listOf("for-each-ref", TAG_MESSAGE_FORMAT, TAGS + name.value))
        return read.flatMap { output -> messageOf(output.output) }
    }

    /**
     * Returns the name of the type.
     *
     * @return `Tags`.
     * @since 1.0.0
     */
    override fun toString(): String = "Tags"

    private fun messageOf(output: String): Outcome<String?, GitFailure> {
        if (output.isEmpty()) return Outcome.Failure(GitFailure.UnknownRevision(NO_SUCH_TAG))
        val message = parseTagMessage(output)
        return message?.let { read -> Outcome.Success(read.value) } ?: Outcome.Failure(GitFailure.Unreadable)
    }
}
