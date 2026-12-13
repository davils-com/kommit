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

import com.davils.kommit.core.GitLimits
import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.stash.StashEntry
import com.davils.kommit.core.stash.StashIndex
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList

internal const val STASH_LIST_FORMAT: String = "--format=%H%x1f%B"
internal const val STASH_COMMIT_FORMAT: String = "--format=%T%x1f%P%x1f%an%x1f%ae%x1f%ad%x1f%cn%x1f%ce%x1f%cd"

private const val ENTRY_FIELDS: Int = 2
private const val COMMIT_FIELDS: Int = 8
private const val PARENTS: Int = 1
private const val AUTHOR: Int = 2
private const val COMMITTER: Int = 5
private const val IDENTITY_FIELDS: Int = 3
private val identityVariables: List<String> = listOf(
    "GIT_AUTHOR_NAME",
    "GIT_AUTHOR_EMAIL",
    "GIT_AUTHOR_DATE",
    "GIT_COMMITTER_NAME",
    "GIT_COMMITTER_EMAIL",
    "GIT_COMMITTER_DATE",
)

internal fun parseStashes(output: String): List<StashEntry>? {
    val records = recordsOf(output).map { record -> record.trimStart(NEWLINE) }
    val entries = records.mapIndexed { index, record -> entryOf(index, record) }
    if (entries.any { entry -> entry == null } || entries.size > GitLimits.MAX_STASH_INDEX + 1) return null
    return entries.filterNotNull().immutableList()
}

internal fun parseStashCommit(output: String): StashCommit? {
    val fields = output.trimEnd(NEWLINE).split(UNIT_SEPARATOR)
    val tree = ObjectId.parseOrNull(fields.first())
    val listed = fields.getOrNull(PARENTS).orEmpty()
    val words = listed.split(' ')
    val parents = words.mapNotNull(ObjectId::parseOrNull)
    val isComplete = fields.size == COMMIT_FIELDS && parents.size == words.size && parents.size in 2..3
    if (!isComplete || tree == null) return null
    val author = fields.subList(fromIndex = AUTHOR, toIndex = AUTHOR + IDENTITY_FIELDS)
    val committer = fields.subList(fromIndex = COMMITTER, toIndex = COMMITTER + IDENTITY_FIELDS)
    val values = author + committer
    return StashCommit(tree = tree, parents = parents, identity = identityVariables.zip(values).toMap())
}

private fun entryOf(index: Int, record: String): StashEntry? {
    val fields = record.split(UNIT_SEPARATOR, limit = ENTRY_FIELDS)
    val id = ObjectId.parseOrNull(fields.first())
    if (fields.size != ENTRY_FIELDS || id == null) return null
    return StashEntry(index = StashIndex(index), id = id, message = fields[1].trimEnd(NEWLINE))
}
