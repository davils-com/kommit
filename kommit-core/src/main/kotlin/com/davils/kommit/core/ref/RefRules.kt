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

package com.davils.kommit.core.ref

import com.davils.kommit.core.GitLimits
import com.davils.kommit.core.isBounded
import com.davils.kommit.core.isControl

private const val SLASH: Char = '/'
private const val DOT: Char = '.'
private const val LOCK_SUFFIX: String = ".lock"
private val forbidden: Set<Char> = setOf(' ', '~', '^', ':', '?', '*', '[', '\\')

internal fun isValidRefName(name: String, isSlashAllowed: Boolean): Boolean {
    val isShaped = isBounded(name, GitLimits.MAX_NAME_LENGTH) && name != "@" && name.first() != '-'
    val isClean = name.none { character -> isControl(character) || character in forbidden }
    val hasNoSequence = ".." !in name && "@{" !in name && "//" !in name
    val isSlashFree = isSlashAllowed || SLASH !in name
    return isShaped && isClean && hasNoSequence && isSlashFree && hasValidEnds(name) && hasValidComponents(name)
}

private fun hasValidEnds(name: String): Boolean {
    val isEdgeClean = name.first() != SLASH && name.last() != SLASH
    return isEdgeClean && name.last() != DOT
}

private fun hasValidComponents(name: String): Boolean {
    val components = name.split(SLASH)
    return components.none { component -> component.startsWith(DOT) || component.endsWith(LOCK_SUFFIX) }
}
