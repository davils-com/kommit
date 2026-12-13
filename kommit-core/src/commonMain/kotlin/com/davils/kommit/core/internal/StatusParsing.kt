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

import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.status.BranchState
import com.davils.kommit.core.status.ConflictKind
import com.davils.kommit.core.status.FileState
import com.davils.kommit.core.status.Status
import com.davils.kommit.core.status.StatusEntry
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList

internal val STATUS_ARGUMENTS: List<String> = listOf(
    "status",
    "--porcelain=v2",
    "-z",
    "--branch",
    "--untracked-files=all",
)

private const val HEADER: String = "# "
private const val OID: String = "branch.oid"
private const val HEAD: String = "branch.head"
private const val UPSTREAM: String = "branch.upstream"
private const val AHEAD_BEHIND: String = "branch.ab"
private const val DETACHED: String = "(detached)"
private const val RENAMED: String = "2 "
private const val ORDINARY_FIELDS: Int = 9
private const val RENAMED_FIELDS: Int = 10
private const val UNMERGED_FIELDS: Int = 11
private const val STATE_FIELD: Int = 1
private const val RENAMED_STEP: Int = 2
private val states: Map<Char, FileState> = mapOf(
    '.' to FileState.Unmodified,
    'M' to FileState.Modified,
    'T' to FileState.TypeChanged,
    'A' to FileState.Added,
    'D' to FileState.Deleted,
    'R' to FileState.Renamed,
    'C' to FileState.Copied,
    'U' to FileState.Unmerged,
)
private val conflicts: Map<String, ConflictKind> = ConflictKind.entries.associateBy { kind -> kind.code }
private val kinds: Map<Char, (String, String?) -> StatusEntry?> = mapOf(
    '1' to { record, _ -> changed(record = record, fields = ORDINARY_FIELDS, original = null) },
    '2' to { record, original -> changed(record = record, fields = RENAMED_FIELDS, original = original) },
    'u' to { record, _ -> unmerged(record) },
    '?' to { record, _ -> untracked(record) },
)

internal fun parseStatus(output: String): Status? {
    val records = output.split(NUL)
    val isHeader: (String) -> Boolean = { record -> record.startsWith(HEADER) }
    val headers = records.filter(isHeader).map { record -> record.removePrefix(HEADER) }
    val entries = entriesOf(records.filterNot(isHeader))
    val branch = branchOf(headers)
    if (entries == null || branch == null) return null
    return Status(branch = branch, entries = entries.immutableList())
}

private fun branchOf(headers: List<String>): BranchState? {
    val values = headers.associate { header -> header.substringBefore(' ') to header.substringAfter(' ') }
    val head = values[HEAD]
    val oid = values[OID]
    if (head == null || oid == null) return null
    val words = values[AHEAD_BEHIND]?.split(' ').orEmpty()
    val counts = words.mapNotNull { count -> count.drop(1).toIntOrNull() }
    return BranchState(
        head = ObjectId.parseOrNull(oid),
        branch = head.takeUnless { name -> name == DETACHED }?.let(RefName::parseOrNull),
        upstream = values[UPSTREAM],
        ahead = counts.getOrElse(0) { 0 },
        behind = counts.getOrElse(1) { 0 },
    )
}

private fun entriesOf(records: List<String>): List<StatusEntry>? {
    val entries = mutableListOf<StatusEntry>()
    var index = 0
    var isReadable = true
    while (index < records.size && isReadable) {
        val record = records[index]
        val step = RENAMED_STEP.takeIf { record.startsWith(RENAMED) } ?: 1
        val original = records.getOrNull(index + 1).takeIf { step == RENAMED_STEP }
        val entry = entryOf(record, original)
        isReadable = entry != null || record.isEmpty()
        entry?.let(entries::add)
        index += step
    }
    return entries.takeIf { isReadable }
}

private fun entryOf(record: String, original: String?): StatusEntry? {
    val kind = record.firstOrNull()?.let(kinds::get) ?: return null
    return kind(record, original)
}

private fun changed(record: String, fields: Int, original: String?): StatusEntry? {
    val parts = record.split(' ', limit = fields)
    val code = parts.getOrNull(STATE_FIELD).orEmpty()
    val staged = code.firstOrNull()?.let(states::get)
    val unstaged = code.getOrNull(1)?.let(states::get)
    val isComplete = parts.size == fields && code.length == 2
    if (!isComplete || staged == null || unstaged == null) return null
    return StatusEntry(path = parts.last(), previousPath = original, staged = staged, unstaged = unstaged)
}

private fun unmerged(record: String): StatusEntry? {
    val code = record.split(' ', limit = UNMERGED_FIELDS).getOrNull(STATE_FIELD)
    val kind = conflicts[code]
    val entry = changed(record = record, fields = UNMERGED_FIELDS, original = null)
    if (kind == null || entry == null) return null
    return StatusEntry(
        path = entry.path,
        previousPath = null,
        staged = entry.staged,
        unstaged = entry.unstaged,
        conflict = kind,
    )
}

private fun untracked(record: String): StatusEntry = StatusEntry(
    path = record.substring(2),
    previousPath = null,
    staged = FileState.Untracked,
    unstaged = FileState.Untracked,
)
