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

package com.davils.kommit.core.metrics

import com.davils.knot.testing.TestProcessResults
import com.davils.kollect.core.meterRegistry
import com.davils.kollect.core.name.LabelKey
import com.davils.kollect.core.name.MetricName
import com.davils.kollect.core.snapshot.HistogramPoint
import com.davils.kollect.core.snapshot.MetricsSnapshot
import com.davils.kollect.core.snapshot.Point
import com.davils.kollect.core.snapshot.SumPoint
import com.davils.kommit.core.fixture.GIT
import com.davils.kommit.core.fixture.repository
import com.davils.kommit.core.fixture.scripted
import com.davils.kommit.core.git
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.validation.report.ValidationException
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.FunSpec
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe

private const val FATAL: Int = 128
private const val STATUS: String = "status"
private val DURATION: MetricName = MetricName.of("kommit.git.command.duration")
private val FAILURES: MetricName = MetricName.of("kommit.git.command.failures")
private val COMMAND: LabelKey = LabelKey.of("command")
private val OUTCOME: LabelKey = LabelKey.of("outcome")
private val KIND: LabelKey = LabelKey.of("kind")

private inline fun <reified P : Point> MetricsSnapshot.pointsOf(name: MetricName): List<P> {
    val points = family(name)?.points.orEmpty()
    return points.filterIsInstance<P>()
}

class GitMetricsTest : FunSpec({
    test("a git records the duration of every command and counts its failures") {
        val registry = meterRegistry()
        val failing = TestProcessResults.exited(exitCode = FATAL, error = "fatal: unknown revision")
        val launcher = scripted { on(GIT, STATUS, result = failing) }
        val repository = launcher.repository { metrics { this.registry = registry } }

        repository.status()

        val snapshot = registry.snapshot()
        val durations = snapshot.pointsOf<HistogramPoint>(DURATION)
        val failures = snapshot.pointsOf<SumPoint>(FAILURES)
        val failed = durations.single { point -> point.labels[OUTCOME] == "failure" }
        failed.labels[COMMAND] shouldBe STATUS
        failed.count shouldBe 1
        durations.any { point -> point.labels[OUTCOME] == "success" } shouldBe true
        val counted = failures.single()
        counted.labels[KIND] shouldBe "unknown_revision"
        counted.value shouldBe 1.0
    }

    test("two gits share the families of one registry") {
        val registry = meterRegistry()
        val first = scripted().repository { metrics { this.registry = registry } }
        val second = scripted().repository { metrics { this.registry = registry } }

        first.status()
        second.status()

        val snapshot = registry.snapshot()
        val status = snapshot.pointsOf<HistogramPoint>(DURATION).single { point -> point.labels[COMMAND] == STATUS }
        status.count shouldBe 2
    }

    test("a registry that refuses the families leaves the git working") {
        val registry = meterRegistry()
        registry.counter("kommit.git.command.duration")
        registry.timer("kommit.git.command.failures")
        val repository = scripted().repository { metrics { this.registry = registry } }

        repository.add(listOf("a.txt")) shouldBe Outcome.Success(Unit)
    }

    test("the settings compare by registry and never show it") {
        val registry = meterRegistry()
        val builder = GitMetricsBuilder()
        builder.registry = registry
        val metrics = builder.build()

        metrics shouldBe GitMetrics(registry)
        metrics.hashCode() shouldBe GitMetrics(registry).hashCode()
        metrics shouldNotBe GitMetrics.None
        GitMetrics.None.hashCode() shouldBe 0
        metrics.toString() shouldBe "GitMetrics(registry=set)"
        GitMetrics.None.toString() shouldBe "GitMetrics(registry=none)"
        builder.toString() shouldBe "GitMetricsBuilder"
        shouldThrow<IllegalStateException> { builder.registry = null }
        shouldThrow<ValidationException> {
            git(scripted()) {
                metrics { }
                metrics { }
            }
        }
    }
})
