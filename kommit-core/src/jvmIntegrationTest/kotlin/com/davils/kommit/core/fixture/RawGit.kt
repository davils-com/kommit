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

package com.davils.kommit.core.fixture

import io.kotest.matchers.shouldBe
import java.io.File

private val IDENTITY: Map<String, String> = mapOf(
    "GIT_CONFIG_GLOBAL" to "/dev/null",
    "GIT_CONFIG_NOSYSTEM" to "1",
    "GIT_AUTHOR_NAME" to "Ada",
    "GIT_AUTHOR_EMAIL" to "ada@example.com",
    "GIT_COMMITTER_NAME" to "Ada",
    "GIT_COMMITTER_EMAIL" to "ada@example.com",
)

fun rawGit(directory: File, vararg arguments: String, input: String = "") {
    val builder = ProcessBuilder(listOf("git", "-C", directory.absolutePath) + arguments)
    builder.redirectErrorStream(true)
    builder.environment().putAll(IDENTITY)
    val process = builder.start()
    process.outputStream.bufferedWriter().use { writer -> writer.write(input) }
    val output = process.inputStream.bufferedReader().readText()
    val exitCode = process.waitFor()
    output shouldBe output.takeIf { exitCode == 0 }
}
