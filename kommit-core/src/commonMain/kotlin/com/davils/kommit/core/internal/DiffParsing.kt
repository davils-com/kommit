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

import com.davils.kommit.core.history.FileChange
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList

private const val TAB: Char = '\t'
private const val BINARY: String = "-"
private const val FIELDS: Int = 3

internal fun parseNumstat(output: String): List<FileChange>? {
    val records = output.split(NUL)
    val changes = mutableListOf<FileChange>()
    var index = 0
    var isReadable = true
    while (index < records.size && isReadable) {
        val fields = records[index].split(TAB, limit = FIELDS)
        val isRename = fields.size == FIELDS && fields[2].isEmpty()
        val paths = listOf(records.getOrNull(index + 1), records.getOrNull(index + 2)).takeIf { isRename }
        val change = changeOf(fields, paths)
        isReadable = change != null || records[index].isEmpty()
        change?.let(changes::add)
        index += FIELDS.takeIf { isRename } ?: 1
    }
    return changes.immutableList().takeIf { isReadable }
}

private fun changeOf(fields: List<String>, paths: List<String?>?): FileChange? {
    val counts = fields.take(2).map { count -> count.toIntOrNull() }
    val isBinary = fields.take(2).all { count -> count == BINARY }
    val isCounted = counts.none { count -> count == null } || isBinary
    val path = paths?.getOrNull(1) ?: fields.getOrNull(2)
    if (fields.size != FIELDS || !isCounted || path.isNullOrEmpty()) return null
    return FileChange(path = path, previousPath = paths?.firstOrNull(), additions = counts[0], deletions = counts[1])
}
