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

import com.davils.kommit.core.diff.DiffLine
import com.davils.kommit.core.diff.DiffLineKind
import com.davils.kommit.core.diff.Hunk
import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList

internal class HunkLines(private val header: HunkHeader, private val lines: List<String>, start: Int) {
    var next: Int = start
        private set

    fun hunk(): Hunk? {
        val read = mutableListOf<DiffLine>()
        var old = header.oldCount
        var new = header.newCount
        var isReadable = true
        while (isReadable && isOpen(old, new)) {
            val line = lines[next]
            val kind = lineKindOf(line)
            old -= 1.takeIf { kind != DiffLineKind.Added } ?: 0
            new -= 1.takeIf { kind != DiffLineKind.Removed } ?: 0
            isReadable = kind != null && old >= 0 && new >= 0
            val following = lines.getOrNull(next + 1)
            kind?.let { found -> read.add(diffLineOf(line, found, following)) }
            next += 2.takeIf { isNoNewline(following) } ?: 1
        }
        val isComplete = isReadable && old == 0 && new == 0
        return Hunk(
            oldStart = header.oldStart,
            oldCount = header.oldCount,
            newStart = header.newStart,
            newCount = header.newCount,
            section = header.section,
            lines = read.immutableList(),
        ).takeIf { isComplete }
    }

    private fun isOpen(old: Int, new: Int): Boolean = (old > 0 || new > 0) && next < lines.size
}
