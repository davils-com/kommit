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

import com.davils.kommit.core.GitFailure
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.comparables.shouldBeLessThan
import java.lang.management.ManagementFactory
import kotlin.time.Duration.Companion.milliseconds
import com.sun.management.ThreadMXBean as AllocationBean

private const val WARM_UP: Int = 20_000
private const val CALLS: Int = 200_000
private const val BUDGET_BYTES: Long = 64L * 1024L
private const val COMMAND: String = "status"

class MetricsCostTest : FunSpec({
    test("a git without a registry records nothing and allocates nothing") {
        val meters = GitMeters(registry = null)
        val tick = 1.milliseconds
        val failure = GitFailure.TimedOut
        val bean = ManagementFactory.getThreadMXBean() as AllocationBean
        val thread = Thread.currentThread().threadId()
        val run = { calls: Int ->
            repeat(calls) {
                meters.completed(command = COMMAND, elapsed = tick)
                meters.failed(command = COMMAND, failure = failure, elapsed = tick)
            }
        }

        run(WARM_UP)
        val before = bean.getThreadAllocatedBytes(thread)
        run(CALLS)
        val allocated = bean.getThreadAllocatedBytes(thread) - before

        allocated shouldBeLessThan BUDGET_BYTES
    }
})
