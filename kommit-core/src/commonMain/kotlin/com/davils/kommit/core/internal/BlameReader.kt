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

import com.davils.kommit.core.history.BlameLine
import com.davils.kommit.core.history.Identity
import com.davils.kommit.core.ref.ObjectId
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList
import kotlin.time.Instant

private const val TAB: Char = '\t'
private const val SPACE: Char = ' '
private const val AUTHOR: String = "author"
private const val AUTHOR_MAIL: String = "author-mail"
private const val AUTHOR_TIME: String = "author-time"
private const val FILENAME: String = "filename"
private val headerSizes: IntRange = 3..4

internal class BlameReader {
    private val described: MutableMap<ObjectId, MutableMap<String, String>> = mutableMapOf()
    private val read: MutableList<BlameLine> = mutableListOf()
    private var header: BlameHeader? = null

    val isComplete: Boolean get() = header == null

    fun lines(): List<BlameLine> = read.immutableList()

    fun read(line: String): Boolean {
        val current = header ?: return started(line)
        val text = line.substring(1).takeIf { line.firstOrNull() == TAB }
        return text?.let { content -> finished(current, content) } ?: describe(current, line)
    }

    private fun started(line: String): Boolean {
        val words = line.split(SPACE)
        val commit = ObjectId.parseOrNull(words.first())
        val original = words.getOrNull(1)?.toIntOrNull()
        val final = words.getOrNull(2)?.toIntOrNull()
        val isHeader = words.size in headerSizes && commit != null && original != null && final != null
        val read = commit?.let { id -> BlameHeader(commit = id, originalLine = original ?: 0, line = final ?: 0) }
        header = read.takeIf { isHeader }
        return isHeader
    }

    private fun describe(current: BlameHeader, line: String): Boolean {
        val fields = described.getOrPut(current.commit) { mutableMapOf() }
        fields[line.substringBefore(SPACE)] = line.substringAfter(SPACE, missingDelimiterValue = "")
        return true
    }

    private fun finished(current: BlameHeader, text: String): Boolean {
        val fields = described[current.commit].orEmpty()
        val author = authorOf(fields)
        val path = fields[FILENAME]?.let(::unquoted)
        header = null
        if (author == null || path == null) return false
        read.add(lineOf(current = current, path = path, author = author, text = text))
        return true
    }

    private fun lineOf(current: BlameHeader, path: String, author: Identity, text: String): BlameLine = BlameLine(
        line = current.line,
        commit = current.commit,
        originalLine = current.originalLine,
        originalPath = path,
        author = author,
        text = text,
    )

    private fun authorOf(fields: Map<String, String>): Identity? {
        val name = fields[AUTHOR]
        val mail = fields[AUTHOR_MAIL]?.removeSurrounding(prefix = "<", suffix = ">")
        val seconds = fields[AUTHOR_TIME]?.toLongOrNull()
        if (name == null || mail == null || seconds == null) return null
        return Identity(name = name, email = mail, at = Instant.fromEpochSeconds(seconds))
    }
}
