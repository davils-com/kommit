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

import com.davils.knot.process.ProcessOutput
import com.davils.knot.process.ProcessStream
import com.davils.kommit.core.GitLimits
import kotlinx.io.Buffer
import kotlinx.io.bytestring.ByteString
import kotlinx.io.indexOf
import kotlinx.io.readByteArray
import kotlinx.io.readByteString
import kotlinx.io.write

private const val NUL_BYTE: Byte = 0
private const val CARRIAGE_RETURN: Byte = '\r'.code.toByte()
private const val LINE_FEED: Byte = '\n'.code.toByte()
private const val MAX_PROGRESS_LINE: Int = 4_096

internal class StreamSink(
    private val outputLimit: Int,
    private val records: (suspend (String) -> Boolean)? = null,
    private val progress: ((String) -> Unit)? = null,
) {
    private val output: Buffer = Buffer()
    private val error: Buffer = Buffer()
    private val line: Buffer = Buffer()

    var isExceeded: Boolean = false
        private set

    var isStopped: Boolean = false
        private set

    suspend fun accept(chunk: ProcessOutput): Boolean {
        when (chunk.stream) {
            ProcessStream.Output -> acceptOutput(chunk.bytes)
            ProcessStream.Error -> acceptError(chunk.bytes)
        }
        return !isExceeded && !isStopped
    }

    suspend fun finish() {
        val rest = output.size.takeIf { records != null && !isExceeded && !isStopped } ?: 0
        if (rest > 0) delivered(output.readByteArray().decodeToString())
        progressed()
    }

    fun outputBytes(): ByteString = output.readByteString()

    fun errorBytes(): ByteString = error.readByteString()

    private suspend fun acceptOutput(bytes: ByteString) {
        output.write(bytes)
        val read = records?.let { deliver -> split(deliver) }
        val limit = GitLimits.MAX_RECORD_LENGTH.takeIf { read != null } ?: outputLimit
        isExceeded = output.size > limit
    }

    private suspend fun split(deliver: suspend (String) -> Boolean) {
        var end = output.indexOf(NUL_BYTE)
        while (end >= 0 && !isStopped) {
            val record = output.readByteArray(end.toInt()).decodeToString()
            output.skip(1)
            isStopped = !deliver(record)
            end = output.indexOf(NUL_BYTE)
        }
    }

    private suspend fun delivered(record: String) {
        records?.let { deliver -> isStopped = !deliver(record) }
    }

    private fun acceptError(bytes: ByteString) {
        error.write(bytes)
        isExceeded = error.size > outputLimit
        if (progress != null) bytes.toByteArray().forEach(::fed)
    }

    private fun fed(byte: Byte) {
        val isEnd = byte == CARRIAGE_RETURN || byte == LINE_FEED
        if (isEnd) progressed()
        if (!isEnd && line.size < MAX_PROGRESS_LINE) line.writeByte(byte)
    }

    private fun progressed() {
        val text = line.readByteArray().decodeToString()
        progress?.takeIf { text.isNotEmpty() }?.invoke(text)
    }
}
