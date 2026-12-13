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

import com.davils.kommit.core.diff.ChangeKind
import com.davils.kommit.core.diff.FilePatch
import com.davils.kommit.core.diff.Patch
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList

internal val PATCH_OPTIONS: List<String> = listOf(
    "--raw",
    "-z",
    "--patch",
    "--no-color",
    "--no-ext-diff",
    "--no-textconv",
    "--no-abbrev",
    "--full-index",
)

private const val RAW_END: String = "\u0000\u0000"
private const val GIT_SECTION: String = "diff --git "
private const val COMBINED_SECTION: String = "diff --cc "
private const val UNMERGED_SECTION: String = "* Unmerged path "
private const val HUNK: String = "@@ "
private const val BINARY: String = "Binary files "
private const val BINARY_PATCH: String = "GIT binary patch"
private val sectionStarts: List<String> = listOf(GIT_SECTION, COMBINED_SECTION, UNMERGED_SECTION)

internal fun parsePatch(output: String): Patch? {
    val records = parseRawRecords(output.substringBefore(RAW_END))
    val patch = output.substringAfter(RAW_END, missingDelimiterValue = "")
    val sections = sectionsOf(patchLinesOf(patch))
    if (records == null || sections == null) return null
    return pairedOf(records, sections)?.let { files -> Patch(files.immutableList()) }
}

private fun patchLinesOf(patch: String): List<String> {
    if (patch.isEmpty()) return emptyList()
    val lines = patch.removeSuffix(NEWLINE.toString())
    return lines.split(NEWLINE)
}

private fun sectionsOf(lines: List<String>): List<List<String>>? {
    val starts = lines.indices.filter { index -> sectionStarts.any { start -> lines[index].startsWith(start) } }
    val isLed = lines.isEmpty() || starts.firstOrNull() == 0
    val ends = starts.drop(1) + lines.size
    return starts.zip(ends) { start, end -> lines.subList(fromIndex = start, toIndex = end) }.takeIf { isLed }
}

private fun pairedOf(records: List<RawRecord>, sections: List<List<String>>): List<FilePatch>? {
    val files = mutableListOf<FilePatch>()
    var next = 0
    var isReadable = true
    records.forEach { record ->
        val section = sections.getOrNull(next)?.takeIf { lines -> belongsTo(record, lines.first()) }
        val isExpected = section != null || record.isCombined
        val file = fileOf(record, section.orEmpty())
        isReadable = isReadable && isExpected && file != null
        file?.let(files::add)
        next += 1.takeIf { section != null } ?: 0
    }
    return files.takeIf { isReadable && next == sections.size }
}

private fun belongsTo(record: RawRecord, start: String): Boolean {
    val expected = COMBINED_SECTION.takeIf { record.isCombined }
        ?: UNMERGED_SECTION.takeIf { record.kind == ChangeKind.Unmerged }
        ?: GIT_SECTION
    return start.startsWith(expected)
}

private fun fileOf(record: RawRecord, section: List<String>): FilePatch? {
    val isPlain = section.firstOrNull()?.startsWith(GIT_SECTION) == true
    val hunked = section.dropWhile { line -> !line.startsWith(HUNK) }
    val body = hunked.takeIf { isPlain }.orEmpty()
    val header = section.take(section.size - body.size)
    val isBinary = header.any { line -> line.startsWith(BINARY) || line == BINARY_PATCH }
    val hunks = parseHunks(body)
    return hunks?.let { read ->
        FilePatch(
            path = record.path,
            previousPath = record.previousPath,
            kind = record.kind,
            similarity = record.similarity,
            oldMode = record.oldMode,
            newMode = record.newMode,
            oldId = record.oldId,
            newId = record.newId,
            isBinary = isBinary,
            hunks = read.immutableList(),
        )
    }
}
