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

import com.davils.kommit.core.merge.RepositoryOperation
import com.davils.kommit.core.ref.ObjectId

internal val OPERATION_HEADS: String = listOf("MERGE_HEAD", "CHERRY_PICK_HEAD", "REVERT_HEAD")
    .joinToString(separator = NEWLINE.toString(), postfix = NEWLINE.toString())

private val operations: List<RepositoryOperation> = listOf(
    RepositoryOperation.Merging,
    RepositoryOperation.CherryPicking,
    RepositoryOperation.Reverting,
)
private const val MISSING: String = " missing"

internal fun parseOperations(output: String): List<RepositoryOperation>? {
    val lines = linesOf(output)
    val isReadable = lines.size == operations.size && lines.all { line -> isPresence(line) }
    if (!isReadable) return null
    return operations.filterIndexed { index, _ -> ObjectId.isValid(lines[index]) }
}

private fun isPresence(line: String): Boolean = ObjectId.isValid(line) || line.endsWith(MISSING)
