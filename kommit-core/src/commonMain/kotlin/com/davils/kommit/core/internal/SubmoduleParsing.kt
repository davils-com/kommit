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
import com.davils.kommit.core.submodule.Submodule
import com.davils.kommit.core.submodule.SubmoduleState

private const val GITLINK_MODE: String = "160000"
private const val TAB: Char = '\t'
private const val SPACE: Char = ' '
private const val DESCRIBED: String = " ("
private const val DESCRIBED_END: String = ")"

internal fun parseGitlinks(output: String): Set<String>? {
    val entries = recordsOf(output)
    val gitlinks = entries.filter { entry -> entry.startsWith(GITLINK_MODE + SPACE) }
    val paths = gitlinks.map { entry -> entry.substringAfter(TAB, missingDelimiterValue = "") }
    return paths.toSet().takeIf { _ -> paths.none(String::isEmpty) }
}

internal fun parseSubmodules(output: String, gitlinks: Set<String>): List<Submodule>? =
    allOrNull(linesOf(output)) { line -> submoduleOf(line, gitlinks) }

private fun submoduleOf(line: String, gitlinks: Set<String>): Submodule? {
    val state = SubmoduleState.entries.firstOrNull { candidate -> candidate.code == line.first() }
    val rest = line.drop(1)
    val id = rest.substringBefore(SPACE)
    val path = pathOf(rest.substringAfter(SPACE, missingDelimiterValue = ""), gitlinks)
    val commit = ObjectId.parseOrNull(id).takeUnless { state == SubmoduleState.Conflicted }
    val isReadable = state == SubmoduleState.Conflicted || commit != null
    if (state == null || path == null || !isReadable) return null
    return Submodule(path = path, commit = commit, state = state)
}

private fun pathOf(text: String, gitlinks: Set<String>): String? {
    val candidates = gitlinks.filter { path -> text == path || isDescribed(text, path) }
    return candidates.maxByOrNull(String::length)
}

private fun isDescribed(text: String, path: String): Boolean =
    text.startsWith(path + DESCRIBED) && text.endsWith(DESCRIBED_END)
