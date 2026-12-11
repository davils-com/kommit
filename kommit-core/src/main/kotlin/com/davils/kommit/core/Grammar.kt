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

package com.davils.kommit.core

private const val DELETE: Char = '\u007f'
private const val SPACE: Char = ' '
private const val DASH: Char = '-'
private const val NUL: Char = '\u0000'

internal fun isControl(character: Char): Boolean = character < SPACE || character == DELETE

internal fun isBounded(text: String, maxLength: Int): Boolean = text.length in 1..maxLength

internal fun isOptionLike(text: String): Boolean = text.startsWith(DASH)

internal fun isPlainToken(text: String, maxLength: Int): Boolean {
    val isClean = text.none { character -> isControl(character) || character == SPACE }
    return isBounded(text, maxLength) && isClean && !isOptionLike(text)
}

internal fun isValidPath(path: String): Boolean =
    isBounded(path, GitLimits.MAX_PATH_LENGTH) && path.none { character -> character == NUL }

internal fun isAbsolutePath(path: String): Boolean {
    val first = path.firstOrNull()
    val isRooted = first == '/' || path.startsWith("\\\\")
    return isRooted || isDrivePath(path)
}

private fun isDrivePath(path: String): Boolean {
    val isLong = path.length >= DRIVE_PREFIX_LENGTH
    val isDrive = isLong && path[0].isLetter() && path[1] == ':'
    return isDrive && (path[2] == '/' || path[2] == '\\')
}

private const val DRIVE_PREFIX_LENGTH: Int = 3
