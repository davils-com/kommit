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
import com.davils.kommit.core.GitConfiguration
import com.davils.kommit.core.Hooks
import com.davils.kommit.core.Signing
import com.davils.kommit.core.Transport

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
    "GIT_TRACE",
    "GIT_TRACE_PACKET",
    "GIT_TRACE_CURL",
    "GIT_PROTOCOL_FROM_USER",
    "GIT_ALLOW_PROTOCOL",
)

private val fixed: List<Pair<String, String>> = listOf(
    "LC_ALL" to "C",
    "GIT_TERMINAL_PROMPT" to "0",
    "GIT_OPTIONAL_LOCKS" to "0",
    "GIT_LITERAL_PATHSPECS" to "1",
    "GIT_PAGER" to "cat",
    "GIT_EDITOR" to NO_EDITOR,
    "GIT_SEQUENCE_EDITOR" to NO_EDITOR,
    "GIT_MERGE_AUTOEDIT" to "no",
    "SSH_ASKPASS" to REFUSING_PROGRAM,
    "SSH_ASKPASS_REQUIRE" to "force",
)

private val hardening: List<Pair<String, String>> = listOf(
    "core.fsmonitor" to FALSE,
    "core.pager" to "cat",
    "core.editor" to NO_EDITOR,
    "sequence.editor" to NO_EDITOR,
    "color.ui" to NEVER,
    "protocol.allow" to NEVER,
    "protocol.ext.allow" to NEVER,
)

private val unsigned: List<Pair<String, String>> = listOf(
    "commit.gpgsign" to FALSE,
    "tag.gpgsign" to FALSE,
    "rebase.gpgsign" to FALSE,
)

private const val NO_EDITOR: String = ":"
private const val FALSE: String = "false"
private const val NEVER: String = "never"
private const val REFUSING_PROGRAM: String = "false"
private const val NO_HOOKS: String = "/dev/null"
private const val EXTRA_HEADER: String = "http.extraHeader"
private const val AUTHORIZATION: String = "Authorization: "
private const val ALWAYS: String = "always"
private const val USER: String = "user"

internal fun gitEnvironment(configuration: GitConfiguration): Environment {
    val settings = buildList {
        addAll(hardening)
        addAll(configuration.transports.map(::allowed))
        addAll(listOfNotNull(hooksOf(configuration.hooks)))
        addAll(unsigned.takeIf { configuration.signing == Signing.Disabled }.orEmpty())
        addAll(listOfNotNull(configuration.authorization?.let { value -> EXTRA_HEADER to AUTHORIZATION + value }))
    }
    return environment(PassableEnvironment(configuration.environment)) {
        redirecting.forEach { name -> remove(name) }
        fixed.forEach { [name, value] -> variable(name = name, value = value) }
        variable(name = "GIT_CONFIG_COUNT", value = settings.size.toString())
        settings.forEachIndexed { index, [key, value] ->
            variable(name = "GIT_CONFIG_KEY_$index", value = key)
            variable(name = "GIT_CONFIG_VALUE_$index", value = value)
        }
    }
}

private fun allowed(transport: Transport): Pair<String, String> {
    val policy = USER.takeIf { transport == Transport.File } ?: ALWAYS
    return "protocol.${transport.protocol}.allow" to policy
}

private fun hooksOf(hooks: Hooks): Pair<String, String>? {
    val disabled = "core.hooksPath" to NO_HOOKS
    return disabled.takeIf { hooks == Hooks.Disabled }
}
