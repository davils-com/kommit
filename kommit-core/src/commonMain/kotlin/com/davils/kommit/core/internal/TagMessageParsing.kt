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

internal const val TAG_MESSAGE_FORMAT: String = "--format=%(objecttype)%00%(contents:signature)%00%(contents)"

private const val TAG_OBJECT: String = "tag"
private const val MESSAGE_FIELDS: Int = 3

internal fun parseTagMessage(output: String): TagMessage? {
    val record = output.removeSuffix(NEWLINE.toString())
    val fields = record.split(NUL, limit = MESSAGE_FIELDS)
    if (fields.size != MESSAGE_FIELDS) return null
    val [type, signature, contents] = fields
    val unsigned = contents.removeSuffix(signature)
    val message = unsigned.trimEnd(NEWLINE).takeIf { type == TAG_OBJECT }
    return TagMessage(message)
}
