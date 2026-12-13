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

import com.davils.knot.environment.Environment
import com.davils.knot.environment.environment

private val redirecting: List<String> = listOf(
    "GIT_DIR",
    "GIT_WORK_TREE",
    "GIT_INDEX_FILE",
    "GIT_OBJECT_DIRECTORY",
    "GIT_ALTERNATE_OBJECT_DIRECTORIES",
    "GIT_COMMON_DIR",
    "GIT_NAMESPACE",
    "GIT_EXEC_PATH",
    "GIT_CONFIG_PARAMETERS",
    "GIT_EXTERNAL_DIFF",
    "GIT_ASKPASS",
    "GIT_EDITOR",
    "GIT_SEQUENCE_EDITOR",
    "GIT_TRACE",
    "GIT_TRACE_PACKET",
    "GIT_TRACE_CURL",
)

private val fixed: List<Pair<String, String>> = listOf(
    "LC_ALL" to "C",
    "GIT_TERMINAL_PROMPT" to "0",
    "GIT_OPTIONAL_LOCKS" to "0",
    "GIT_LITERAL_PATHSPECS" to "1",
    "GIT_PAGER" to "cat",
)

private val hardening: List<Pair<String, String>> = listOf(
    "protocol.ext.allow" to "never",
    "core.fsmonitor" to "false",
    "core.pager" to "cat",
    "color.ui" to "never",
)

private const val EXTRA_HEADER: String = "http.extraHeader"
private const val AUTHORIZATION: String = "Authorization: "

internal fun gitEnvironment(base: Environment, authorization: String?): Environment {
    val header = authorization?.let { value -> EXTRA_HEADER to AUTHORIZATION + value }
    val settings = hardening + listOfNotNull(header)
    return environment(base) {
        redirecting.forEach { name -> remove(name) }
        fixed.forEach { (name, value) -> variable(name = name, value = value) }
        variable(name = "GIT_CONFIG_COUNT", value = settings.size.toString())
        settings.forEachIndexed { index, (key, value) ->
            variable(name = "GIT_CONFIG_KEY_$index", value = key)
            variable(name = "GIT_CONFIG_VALUE_$index", value = value)
        }
    }
}
