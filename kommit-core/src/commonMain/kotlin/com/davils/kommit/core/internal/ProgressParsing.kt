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

import com.davils.kommit.core.transfer.TransferPhase
import com.davils.kommit.core.transfer.TransferProgress

private const val REMOTE: String = "remote: "
private const val LABEL_END: String = ": "
private const val DONE: String = "done."
private const val OPEN: Char = '('
private const val CLOSE: Char = ')'
private const val SLASH: Char = '/'
private const val COMMA: Char = ','

internal fun parseProgress(line: String): TransferProgress? {
    val isRemote = line.startsWith(REMOTE)
    val text = line.removePrefix(REMOTE)
    val phase = TransferPhase.entries.firstOrNull { candidate -> text.startsWith(candidate.label + LABEL_END) }
    val counts = phase?.let { found -> countsOf(text.removePrefix(found.label + LABEL_END).trim()) }
    if (phase == null || counts == null) return null
    val isComplete = text.trimEnd().endsWith(DONE)
    return TransferProgress(
        phase = phase,
        done = counts[0],
        total = counts.getOrNull(1),
        isRemote = isRemote,
        isComplete = isComplete,
    )
}

private fun countsOf(rest: String): List<Long>? {
    val isRatio = OPEN in rest
    val inner = rest.substringAfter(OPEN).substringBefore(CLOSE)
    val ratio = inner.split(SLASH)
    val plain = listOf(rest.substringBefore(COMMA))
    val numbers = (ratio.takeIf { isRatio } ?: plain).map(String::toLongOrNull)
    return numbers.filterNotNull().takeIf { found -> found.size == numbers.size && found.isNotEmpty() }
}
