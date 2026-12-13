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

import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.worktree.Worktree

private const val WORKTREE_FIELD: String = "worktree "
private const val HEAD_FIELD: String = "HEAD "
private const val BRANCH_FIELD: String = "branch "
private const val LOCAL_BRANCHES_PREFIX: String = "refs/heads/"
private const val BARE_FIELD: String = "bare"
private const val LOCKED_FIELD: String = "locked"
private const val PRUNABLE_FIELD: String = "prunable"
private const val WORKTREE_RECORD_END: String = "\u0000\u0000"

internal fun parseWorktrees(output: String): List<Worktree>? {
    val records = output.split(WORKTREE_RECORD_END).filter { record -> record.isNotEmpty() }
    return allOrNull(records) { record -> worktreeOf(record.split(NUL)) }
}

private fun worktreeOf(fields: List<String>): Worktree? {
    val first = fields.first()
    val path = first.removePrefix(WORKTREE_FIELD).takeIf { first.startsWith(WORKTREE_FIELD) }
    val headText = valueOf(fields, HEAD_FIELD)
    val head = headText?.let(ObjectId::parseOrNull)
    val branchText = valueOf(fields, BRANCH_FIELD)
    val branch = branchText?.let(::branchOf)
    val isReadable = (headText == null || head != null) && (branchText == null || branch != null)
    if (path.isNullOrEmpty() || !isReadable) return null
    return Worktree(
        path = path,
        head = head?.takeUnless(::isUnborn),
        branch = branch,
        isBare = BARE_FIELD in fields,
        isLocked = fields.any { field -> isFlag(field, LOCKED_FIELD) },
        isPrunable = fields.any { field -> isFlag(field, PRUNABLE_FIELD) },
    )
}

private fun valueOf(fields: List<String>, prefix: String): String? =
    fields.firstOrNull { field -> field.startsWith(prefix) }?.removePrefix(prefix)

private fun branchOf(ref: String): RefName? {
    val name = ref.removePrefix(LOCAL_BRANCHES_PREFIX).takeIf { ref.startsWith(LOCAL_BRANCHES_PREFIX) }
    return name?.let(RefName::parseOrNull)
}

private fun isUnborn(id: ObjectId): Boolean = id.value.all { character -> character == '0' }

private fun isFlag(field: String, name: String): Boolean = field == name || field.startsWith("$name ")
