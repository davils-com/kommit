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

import com.davils.knot.process.ProcessLauncher
import com.davils.knot.testing.ScriptedLauncher
import com.davils.knot.testing.TestProcessResults
import com.davils.kommit.core.GitBuilder
import com.davils.kommit.core.Repository
import com.davils.kommit.core.git
import com.davils.kore.core.outcome.getOrNull

const val GIT: String = "git"
private const val REV_PARSE: String = "rev-parse"
const val ROOT: String = "/repo"

fun scripted(block: ScriptedLauncher.() -> Unit = {}): ScriptedLauncher {
    val launcher = ScriptedLauncher(fallback = TestProcessResults.exited())
    launcher.block()
    launcher.on(GIT, "version", result = TestProcessResults.exited(output = "git version $CURRENT_VERSION"))
    launcher.on(GIT, REV_PARSE, "--is-bare-repository", result = TestProcessResults.exited(output = "false\n/r\n"))
    launcher.on(GIT, REV_PARSE, "--show-toplevel", result = TestProcessResults.exited(output = "$ROOT\n"))
    launcher.on(GIT, REV_PARSE, "--verify", "--quiet", result = TestProcessResults.exited(exitCode = 1))
    return launcher
}

suspend fun ProcessLauncher.repository(configure: GitBuilder.() -> Unit = {}): Repository {
    val opened = git(this, configure).open(ROOT)
    return requireNotNull(opened.getOrNull())
}

fun ScriptedLauncher.lines(): List<String> = commands.map { command -> command.arguments.joinToString(" ") }

fun ScriptedLauncher.settings(): Map<String?, String?> {
    val variables = commands.last().environment
    val count = variables.variable("GIT_CONFIG_COUNT").orEmpty()
    return (0 until count.toInt()).associate { index ->
        variables.variable("GIT_CONFIG_KEY_$index") to variables.variable("GIT_CONFIG_VALUE_$index")
    }
}
