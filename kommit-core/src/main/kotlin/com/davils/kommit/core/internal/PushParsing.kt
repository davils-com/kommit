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

import com.davils.kommit.core.ref.PushReport
import com.davils.kommit.core.ref.RefUpdate
import com.davils.kommit.core.ref.UpdateStatus
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList

private const val TAB: Char = '\t'
private const val FIELDS: Int = 3
private const val FLAG_LENGTH: Int = 1
private val statuses: Map<Char, UpdateStatus> = mapOf(
    ' ' to UpdateStatus.FastForward,
    '+' to UpdateStatus.Forced,
    '-' to UpdateStatus.Deleted,
    '*' to UpdateStatus.Created,
    '!' to UpdateStatus.Rejected,
    '=' to UpdateStatus.UpToDate,
)

internal fun parsePush(output: String): PushReport {
    val updates = linesOf(output).mapNotNull(::updateOf)
    return PushReport(updates = updates.immutableList())
}

private fun updateOf(line: String): RefUpdate? {
    val fields = line.split(TAB, limit = FIELDS)
    val flag = fields.first()
    val status = flag.singleOrNull()?.let(statuses::get)
    if (fields.size != FIELDS || flag.length != FLAG_LENGTH || status == null) return null
    val refs = fields[1]
    return RefUpdate(
        source = refs.substringBefore(':').ifEmpty { null },
        destination = refs.substringAfter(':'),
        status = status,
        summary = fields[2],
    )
}
