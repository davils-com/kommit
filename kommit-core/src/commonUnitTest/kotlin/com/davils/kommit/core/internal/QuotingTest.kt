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

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

private val CODES: List<Int> = listOf(7, 8, 9, 10, 11, 12, 13, 34, 92)
private val ESCAPED: String = CODES.joinToString(separator = "") { code -> Char(code).toString() }

class QuotingTest : FunSpec({
    test("reads plain and C-quoted paths") {
        unquoted("plain") shouldBe "plain"
        unquoted("\"a b\"") shouldBe "a b"
        unquoted(""""\a\b\t\n\v\f\r\"\\"""") shouldBe ESCAPED
        unquoted(""""\303\274"""") shouldBe "\u00fc"
    }

    test("refuses quoting it cannot read") {
        val refused = listOf(""""open""", """"\x"""", """"\777"""", """"\30"""", """"\303"""", """"\"""")
        refused.forEach { text -> unquoted(text) shouldBe null }
    }
})
