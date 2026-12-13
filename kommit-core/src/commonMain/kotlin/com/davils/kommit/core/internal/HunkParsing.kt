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

import com.davils.kommit.core.diff.DiffLine
import com.davils.kommit.core.diff.DiffLineKind
import com.davils.kommit.core.diff.Hunk

private const val HUNK_START: String = "@@ -"
private const val HUNK_END: String = " @@"
private const val NO_NEWLINE: Char = '\\'
private const val COMMA: Char = ','
private const val SPACE: Char = ' '
private const val PLUS: Char = '+'
private const val RANGES: Int = 2
private val markers: Map<Char, DiffLineKind> = mapOf(
    ' ' to DiffLineKind.Context,
    '+' to DiffLineKind.Added,
    '-' to DiffLineKind.Removed,
)

internal fun parseHunks(lines: List<String>): List<Hunk>? {
    val hunks = mutableListOf<Hunk>()
    var index = 0
    var isReadable = true
    while (index < lines.size && isReadable) {
        val header = hunkHeaderOf(lines[index])
        val reader = header?.let { found -> HunkLines(found, lines, start = index + 1) }
        val hunk = reader?.hunk()
        isReadable = hunk != null
        hunk?.let(hunks::add)
        index = reader?.next ?: lines.size
    }
    return hunks.takeIf { isReadable }
}

internal fun hunkHeaderOf(line: String): HunkHeader? {
    val body = line.removePrefix(HUNK_START)
    val ranges = body.substringBefore(HUNK_END).split(SPACE)
    val old = rangeOf(ranges.first())
    val new = newRangeOf(ranges.getOrNull(1))
    val isHeader = line.startsWith(HUNK_START) && HUNK_END in line && ranges.size == RANGES
    if (!isHeader || old == null || new == null) return null
    val section = line.substringAfter(HUNK_END).removePrefix(SPACE.toString())
    return HunkHeader(oldStart = old[0], oldCount = old[1], newStart = new[0], newCount = new[1], section = section)
}

private fun newRangeOf(text: String?): List<Int>? {
    val isNew = text?.firstOrNull() == PLUS
    return text?.takeIf { isNew }?.let { range -> rangeOf(range.drop(1)) }
}

private fun rangeOf(text: String): List<Int>? {
    val numbers = text.split(COMMA).map(String::toIntOrNull)
    val start = numbers.first()
    val count = numbers.getOrElse(1) { 1 }
    val isRange = numbers.size <= 2 && start != null && count != null && start >= 0 && count >= 0
    return listOfNotNull(start, count).takeIf { isRange }
}

internal fun lineKindOf(line: String): DiffLineKind? {
    val marker = line.firstOrNull() ?: SPACE
    return markers[marker]
}

internal fun isNoNewline(line: String?): Boolean = line?.firstOrNull() == NO_NEWLINE

internal fun diffLineOf(line: String, kind: DiffLineKind, next: String?): DiffLine =
    DiffLine(kind = kind, text = line.drop(1), hasNewline = !isNoNewline(next))
