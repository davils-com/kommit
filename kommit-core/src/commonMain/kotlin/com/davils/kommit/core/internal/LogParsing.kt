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

@file:OptIn(DavilsInternal::class)

package com.davils.kommit.core.internal

import com.davils.kommit.core.history.Commit
import com.davils.kommit.core.history.Identity
import com.davils.kommit.core.ref.ObjectId
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import kotlin.time.Instant

internal const val LOG_FORMAT: String = "--format=%H%x1f%P%x1f%an%x1f%ae%x1f%at%x1f%cn%x1f%ce%x1f%ct%x1f%B"

private const val FIELDS: Int = 9
private const val AUTHOR: Int = 2
private const val COMMITTER: Int = 5
private const val MESSAGE: Int = 8

internal fun parseCommit(record: String): Commit? = commitOf(record.trimStart(NEWLINE))

internal fun parseLog(output: String): List<Commit>? {
    val commits = recordsOf(output).map { record -> commitOf(record.trimStart(NEWLINE)) }
    if (commits.any { commit -> commit == null }) return null
    return commits.filterNotNull().immutableList()
}

private fun commitOf(record: String): Commit? {
    val fields = record.split(UNIT_SEPARATOR, limit = FIELDS)
    val id = ObjectId.parseOrNull(fields.first())
    val parents = fields.getOrNull(1)?.let(::parentsOf)
    val author = identityOf(fields, AUTHOR)
    val committer = identityOf(fields, COMMITTER)
    val isComplete = fields.size == FIELDS && parents != null && id != null
    if (!isComplete || author == null || committer == null) return null
    return Commit(
        id = id,
        parents = parents.immutableList(),
        author = author,
        committer = committer,
        message = fields[MESSAGE].trimEnd(NEWLINE),
    )
}

private fun parentsOf(text: String): List<ObjectId>? {
    val words = text.split(' ').filter(String::isNotEmpty)
    val parents = words.mapNotNull(ObjectId::parseOrNull)
    return parents.takeIf { parents.size == words.size }
}

internal fun identityOf(fields: List<String>, start: Int): Identity? {
    val seconds = fields.getOrNull(start + 2)?.toLongOrNull() ?: return null
    return Identity(name = fields[start], email = fields[start + 1], at = Instant.fromEpochSeconds(seconds))
}
