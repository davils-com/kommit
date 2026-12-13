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

import com.davils.kommit.core.ref.Branch
import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.ref.Remote
import com.davils.kommit.core.ref.RemoteName
import com.davils.kommit.core.ref.RemoteUrl
import com.davils.kommit.core.ref.Tag
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList

internal const val BRANCH_FORMAT: String = "--format=%(refname)%00%(objectname)%00%(HEAD)%00%(upstream:short)"
internal const val TAG_FORMAT: String = "--format=%(refname)%00%(objectname)%00%(*objectname)%00%(objecttype)" +
    "%00%(taggername)%00%(taggeremail:trim)%00%(taggerdate:unix)"
internal const val BRANCHES: String = "refs/heads/"
internal const val TAGS: String = "refs/tags/"

private const val CURRENT: String = "*"
private const val BRANCH_FIELDS: Int = 4
private const val TAG_FIELDS: Int = 7
private const val TAGGER_START: Int = 4
private const val TAG_OBJECT: String = "tag"
private const val REMOTE_PREFIX: String = "remote."
private const val URL_SUFFIX: String = ".url"

internal fun parseBranches(output: String): List<Branch>? = allOrNull(linesOf(output), ::branchOf)

internal fun parseTags(output: String): List<Tag>? = allOrNull(linesOf(output), ::tagOf)

internal fun parseRemotes(output: String): List<Remote> {
    val remotes = recordsOf(output).mapNotNull(::remoteOf)
    return remotes.immutableList()
}

private fun remoteOf(record: String): Remote? {
    val key = record.substringBefore(NEWLINE)
    val name = key.removePrefix(REMOTE_PREFIX).removeSuffix(URL_SUFFIX)
    val url = RemoteUrl.parseOrNull(record.substringAfter(NEWLINE))
    return RemoteName.parseOrNull(name)?.let { remote -> Remote(name = remote, url = url) }
}

private fun branchOf(line: String): Branch? {
    val fields = line.split(NUL)
    val name = RefName.parseOrNull(fields.first().removePrefix(BRANCHES))
    val head = fields.getOrNull(1)?.let(ObjectId::parseOrNull)
    if (fields.size != BRANCH_FIELDS || name == null || head == null) return null
    return Branch(name = name, head = head, isCurrent = fields[2] == CURRENT, upstream = fields[3].ifEmpty { null })
}

private fun tagOf(line: String): Tag? {
    val fields = line.split(NUL)
    val name = RefName.parseOrNull(fields.first().removePrefix(TAGS))
    val peeled = fields.getOrNull(2).orEmpty()
    val target = ObjectId.parseOrNull(peeled.ifEmpty { fields.getOrNull(1).orEmpty() })
    val isAnnotated = fields.getOrNull(3) == TAG_OBJECT
    val tagger = identityOf(fields, TAGGER_START).takeIf { isAnnotated }
    val hasTagger = fields.drop(TAGGER_START).any(String::isNotEmpty)
    val isReadable = fields.size == TAG_FIELDS && (tagger != null || !hasTagger)
    if (!isReadable || name == null || target == null) return null
    return Tag(name = name, target = target, isAnnotated = isAnnotated, tagger = tagger)
}

internal inline fun <T : Any> allOrNull(lines: List<String>, read: (String) -> T?): List<T>? {
    val values = lines.map(read)
    if (values.any { value -> value == null }) return null
    return values.filterNotNull().immutableList()
}
