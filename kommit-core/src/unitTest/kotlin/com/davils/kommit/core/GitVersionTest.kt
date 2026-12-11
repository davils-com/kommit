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

import com.davils.kommit.core.fixture.CURRENT_VERSION
import com.davils.kommit.core.fixture.OLD_VERSION
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

class GitVersionTest : FunSpec({
    test("versions compare by major, minor and patch") {
        val patched = GitVersion(major = 2, minor = 38, patch = 1)
        val next = GitVersion(major = 3, minor = 0, patch = 0)

        (GitVersion.MINIMUM < patched) shouldBe true
        (next > CURRENT_VERSION) shouldBe true
        (OLD_VERSION < GitVersion.MINIMUM) shouldBe true
        GitVersion.MINIMUM.toString() shouldBe "2.38.0"
        GitVersion(major = 2, minor = 38, patch = 0) shouldBe GitVersion.MINIMUM
        CURRENT_VERSION.hashCode() shouldBe GitVersion(major = 2, minor = 47, patch = 1).hashCode()
        CURRENT_VERSION shouldNotBe OLD_VERSION
        CURRENT_VERSION shouldNotBe Unit
    }
})
