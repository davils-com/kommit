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

import com.davils.kore.core.failure.isolated

private const val QUOTE: Char = '"'
private const val ESCAPE: Char = '\\'
private const val OCTAL_DIGITS: Int = 3
private const val OCTAL: Int = 8
private const val MAX_BYTE: Int = 255
private val escapes: Map<Char, Char> = mapOf(
    'a' to '\u0007',
    'b' to '\b',
    't' to '\t',
    'n' to '\n',
    'v' to '\u000b',
    'f' to '\u000c',
    'r' to '\r',
    QUOTE to QUOTE,
    ESCAPE to ESCAPE,
)

internal fun unquoted(text: String): String? {
    val isQuoted = text.length >= 2 && text.first() == QUOTE && text.last() == QUOTE
    if (!isQuoted) return text.takeUnless { text.startsWith(QUOTE) }
    val bytes = bytesOf(text.substring(startIndex = 1, endIndex = text.length - 1))
    return bytes?.let { decoded -> strictText(decoded) }
}

private fun bytesOf(body: String): ByteArray? {
    val bytes = mutableListOf<Byte>()
    var index = 0
    var isReadable = true
    while (index < body.length && isReadable) {
        val step = stepAt(body, index)
        val end = minOf(a = index + step, b = body.length)
        val decoded = decodedOf(body.substring(startIndex = index, endIndex = end))
        isReadable = decoded != null
        decoded?.let(bytes::addAll)
        index += step
    }
    return bytes.toByteArray().takeIf { isReadable }
}

private fun stepAt(body: String, index: Int): Int {
    val isEscape = body[index] == ESCAPE
    val isOctal = body.getOrNull(index + 1)?.isDigit() == true
    val escaped = (OCTAL_DIGITS + 1).takeIf { isOctal } ?: 2
    return escaped.takeIf { isEscape } ?: 1
}

private fun decodedOf(token: String): List<Byte>? {
    if (token.first() != ESCAPE) return token.encodeToByteArray().toList()
    return escapeOf(token.drop(1))
}

private fun escapeOf(code: String): List<Byte>? {
    val octal = code.toIntOrNull(OCTAL)?.takeIf { value -> code.length == OCTAL_DIGITS && value <= MAX_BYTE }
    val named = code.singleOrNull()?.let(escapes::get)
    val byte = octal?.toByte() ?: named?.let(::byteOf)
    return byte?.let { value -> listOf(value) }
}

private fun byteOf(character: Char): Byte = character.code.toByte()

private fun strictText(bytes: ByteArray): String? =
    isolated { bytes.decodeToString(throwOnInvalidSequence = true) }.getOrNull()
