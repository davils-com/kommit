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

package com.davils.kommit.core.internal.log

import com.davils.kollect.core.Family
import com.davils.kollect.core.MeterRegistry
import com.davils.kollect.core.meter.Counter
import com.davils.kollect.core.meter.Timer
import com.davils.kommit.core.GitFailure
import com.davils.kore.core.failure.isolated
import kotlin.time.Duration

private const val DURATION: String = "kommit.git.command.duration"
private const val FAILURES: String = "kommit.git.command.failures"
private const val COMMAND: String = "command"
private const val OUTCOME: String = "outcome"
private const val KIND: String = "kind"
private const val SUCCESS: String = "success"
private const val FAILURE: String = "failure"
private const val DURATION_DESCRIPTION: String = "How long the git commands of kommit took"
private const val FAILURES_DESCRIPTION: String = "The git commands of kommit that failed, by the kind of failure"

internal class GitMeters(registry: MeterRegistry?) {
    private val durations: Family<Timer>? = registry?.let { meters -> isolated { durationsOf(meters) }.getOrNull() }
    private val failures: Family<Counter>? = registry?.let { meters -> isolated { failuresOf(meters) }.getOrNull() }

    fun completed(command: String, elapsed: Duration) {
        durations?.let { family -> isolated { family.with(command, SUCCESS).record(elapsed) } }
    }

    fun failed(command: String, failure: GitFailure, elapsed: Duration) {
        durations?.let { family -> isolated { family.with(command, FAILURE).record(elapsed) } }
        failures?.let { family -> isolated { family.with(command, kindOf(failure)).increment() } }
    }

    private fun durationsOf(registry: MeterRegistry): Family<Timer> {
        val declared = registry.timer(DURATION) {
            description = DURATION_DESCRIPTION
            labelKeys(COMMAND, OUTCOME)
        }
        return declared.family
    }

    private fun failuresOf(registry: MeterRegistry): Family<Counter> {
        val declared = registry.counter(FAILURES) {
            description = FAILURES_DESCRIPTION
            labelKeys(COMMAND, KIND)
        }
        return declared.family
    }
}
