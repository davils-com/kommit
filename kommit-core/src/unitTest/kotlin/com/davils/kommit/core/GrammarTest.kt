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

import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe

class GrammarTest : FunSpec({
    test("absolute paths are rooted, network shares or drive paths") {
        val absolute = listOf("/srv", """\\server\share""", """C:\Git""", "c:/git")
        absolute.forEach { path -> isAbsolutePath(path) shouldBe true }
        listOf("", "srv", "C:", "C:git", "1:/x", "CC/x", "\\single").forEach { path ->
            isAbsolutePath(path) shouldBe false
        }
    }

    test("plain tokens hold no spaces or control characters and never start with a dash") {
        isPlainToken(text = "main", maxLength = 8) shouldBe true
        listOf("", "-main", "a b", "a" + Char(0), "toolongtoken").forEach { text ->
            isPlainToken(text = text, maxLength = 8) shouldBe false
        }
        isOptionLike("--x") shouldBe true
        isOptionLike("") shouldBe false
    }
})
