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
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import kotlinx.io.bytestring.decodeToString
import kotlinx.io.bytestring.encodeToByteString

private const val LIMIT: Int = 8
private const val PROGRESS_LIMIT: Int = 4_096

private fun output(text: String): ProcessOutput = ProcessOutput(ProcessStream.Output, text.encodeToByteString())

private fun error(text: String): ProcessOutput = ProcessOutput(ProcessStream.Error, text.encodeToByteString())

class StreamSinkTest : FunSpec({
    test("records are split at NUL across chunks, and the rest is delivered at the end") {
        val records = mutableListOf<String>()
        val sink = StreamSink(outputLimit = LIMIT, records = { record -> records.add(record) })

        sink.accept(output("ab\u0000c")) shouldBe true
        sink.accept(output("d\u0000e")) shouldBe true
        sink.finish()

        records shouldBe listOf("ab", "cd", "e")
    }

    test("a collector that declines stops the stream") {
        val records = mutableListOf<String>()
        val sink = StreamSink(outputLimit = LIMIT, records = { record -> records.add(record) && records.size < 1 })

        sink.accept(output("a\u0000b\u0000")) shouldBe false
        sink.finish()

        sink.isStopped shouldBe true
        records shouldBe listOf("a")
    }

    test("records are bounded per record, not by the output limit") {
        val sink = StreamSink(outputLimit = 1, records = { true })

        sink.accept(output("abc\u0000".repeat(LIMIT))) shouldBe true
        sink.accept(output("x".repeat(GitLimits.MAX_RECORD_LENGTH + 1))) shouldBe false
        sink.isExceeded shouldBe true
    }

    test("buffered output and error are bounded by the output limit") {
        val sink = StreamSink(outputLimit = LIMIT)

        sink.accept(output("1234")) shouldBe true
        sink.accept(error("5678")) shouldBe true
        sink.outputBytes().decodeToString() shouldBe "1234"
        sink.errorBytes().decodeToString() shouldBe "5678"
        StreamSink(outputLimit = LIMIT).accept(output("x".repeat(LIMIT + 1))) shouldBe false
        StreamSink(outputLimit = LIMIT).accept(error("x".repeat(LIMIT + 1))) shouldBe false
    }

    test("progress lines end at carriage returns and line feeds and are bounded") {
        val lines = mutableListOf<String>()
        val sink = StreamSink(outputLimit = Int.MAX_VALUE, progress = { line -> lines.add(line) })

        sink.accept(error("one\rtw"))
        sink.accept(error("o\n\nthree"))
        sink.accept(error("y".repeat(PROGRESS_LIMIT + 1)))
        sink.finish()

        lines shouldBe listOf("one", "two", "three" + "y".repeat(PROGRESS_LIMIT - "three".length))
    }
})
