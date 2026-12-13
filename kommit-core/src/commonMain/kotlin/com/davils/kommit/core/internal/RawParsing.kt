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

package com.davils.kommit.core.internal

import com.davils.kommit.core.diff.ChangeKind
import com.davils.kommit.core.diff.FileMode
import com.davils.kommit.core.ref.ObjectId

private const val COLON: Char = ':'
private const val SPACE: Char = ' '
private const val ZERO: Char = '0'
private const val SIMPLE_FIELDS: Int = 5
private const val MAX_SIMILARITY: Int = 100

internal fun parseRawRecords(raw: String): List<RawRecord>? {
    val tokens = recordsOf(raw)
    val records = mutableListOf<RawRecord>()
    var index = 0
    var isReadable = true
    while (index < tokens.size && isReadable) {
        val header = rawHeaderOf(tokens[index])
        val count = header?.pathCount ?: 0
        val paths = tokens.subList(fromIndex = minOf(a = index + 1, b = tokens.size), toIndex = tokens.size).take(count)
        isReadable = header != null && paths.size == count && paths.all(String::isNotEmpty)
        header?.takeIf { isReadable }?.let { read -> records.add(read.recordOf(paths)) }
        index += count + 1
    }
    return records.takeIf { isReadable }
}

private fun rawHeaderOf(token: String): RawHeader? {
    val colons = token.takeWhile { character -> character == COLON }.length
    val fields = token.drop(colons).split(SPACE)
    val isShaped = colons >= 1 && fields.size == SIMPLE_FIELDS + (colons - 1) * 2
    if (!isShaped) return null
    return headerOf(fields, parents = colons)
}

private fun headerOf(fields: List<String>, parents: Int): RawHeader? {
    val modes = fields.take(parents + 1).mapNotNull(::modeOf)
    val ids = fields.subList(fromIndex = parents + 1, toIndex = 2 * parents + 2).mapNotNull(::idOf)
    val status = fields.last()
    val kind = ChangeKind.Unmerged.takeIf { parents > 1 } ?: kindOf(status)
    val score = status.drop(1)
    val similarity = score.takeIf(String::isNotEmpty)?.toIntOrNull()
    val isScored = status.length == 1 || parents > 1 || similarity in 0..MAX_SIMILARITY
    val isReadable = kind != null && isScored && modes.size == parents + 1 && ids.size == parents + 1
    return kind?.takeIf { isReadable }?.let { found ->
        RawHeader(
            kind = found,
            isCombined = parents > 1,
            similarity = similarity.takeIf { parents == 1 },
            oldMode = modes.first().value,
            newMode = modes.last().value,
            oldId = ids.first().value.takeIf { parents == 1 },
            newId = ids.last().value,
        )
    }
}

private fun kindOf(status: String): ChangeKind? =
    ChangeKind.entries.firstOrNull { kind -> kind.code == status.firstOrNull() }

private fun modeOf(code: String): Present<FileMode>? {
    val mode = FileMode.entries.firstOrNull { candidate -> candidate.code == code }
    val isAbsent = code.isNotEmpty() && code.all { character -> character == ZERO }
    return Present(mode).takeIf { mode != null || isAbsent }
}

private fun idOf(text: String): Present<ObjectId>? {
    val id = ObjectId.parseOrNull(text)
    val isZero = text.all { character -> character == ZERO }
    return id?.let { found -> Present(found.takeUnless { isZero }) }
}
