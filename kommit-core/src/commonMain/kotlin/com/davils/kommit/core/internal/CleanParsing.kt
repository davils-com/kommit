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

import com.davils.kore.core.annotation.DavilsInternal
import com.davils.kore.core.collection.immutableList

private val cleanPrefixes: List<String> = listOf("Would remove ", "Removing ")
private val skipPrefixes: List<String> = listOf("Would skip repository ", "Skipping repository ")

internal fun parseClean(output: String): List<String>? {
    val removed = linesOf(output).filterNot { line -> skipPrefixes.any { prefix -> line.startsWith(prefix) } }
    val paths = removed.map(::cleanedOf)
    if (paths.any { path -> path == null }) return null
    return paths.filterNotNull().immutableList()
}

private fun cleanedOf(line: String): String? {
    val prefix = cleanPrefixes.firstOrNull { candidate -> line.startsWith(candidate) }
    return prefix?.let { found -> unquoted(line.removePrefix(found)) }
}
