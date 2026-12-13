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

import com.davils.knot.process.Command
import com.davils.knot.process.ProcessLauncher
import com.davils.knot.process.ProcessResult
import com.davils.knot.process.RunningProcess
import com.davils.knot.testing.ScriptedLauncher

class SequencedLauncher(private val scripted: ScriptedLauncher = scripted()) : ProcessLauncher {
    private val queues: MutableList<Pair<List<String>, ArrayDeque<ProcessResult>>> = mutableListOf()
    private val answered: MutableList<Command> = mutableListOf()

    val commands: List<Command> get() = answered.toList()

    fun queue(vararg arguments: String, results: List<ProcessResult>) {
        queues.add(arguments.toList() to ArrayDeque(results))
    }

    fun lines(): List<String> = answered.map { command -> command.arguments.joinToString(" ") }

    override suspend fun run(command: Command): ProcessResult {
        answered.add(command)
        val queue = queues.firstOrNull { [arguments, results] ->
            command.arguments.startsWith(arguments) && results.isNotEmpty()
        }
        val queued = queue?.run { second.removeFirst() }
        return queued ?: scripted.run(command)
    }

    override suspend fun start(command: Command): RunningProcess {
        answered.add(command)
        return scripted.start(command)
    }

    private fun List<String>.startsWith(prefix: List<String>): Boolean = take(prefix.size) == prefix
}
