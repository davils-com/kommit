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

import com.davils.kommit.core.history.AheadBehind

private const val TAB: Char = '\t'
private const val COUNTS: Int = 2

internal fun parseAheadBehind(output: String): AheadBehind? {
    val fields = output.trimEnd(NEWLINE).split(TAB)
    val counts = fields.mapNotNull(String::toIntOrNull)
    if (counts.size != COUNTS) return null
    return AheadBehind(ahead = counts[0], behind = counts[1])
}

internal fun parseDescription(output: String): String? {
    val description = output.trimEnd(NEWLINE)
    return description.takeIf { text -> text.isNotEmpty() && NEWLINE !in text }
}
