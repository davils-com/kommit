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

import com.davils.knot.environment.Environment
import com.davils.kommit.core.fixture.isFailed
import com.davils.kommit.core.fixture.isolatedGit
import com.davils.kommit.core.fixture.value
import com.davils.kommit.core.fixture.write
import com.davils.kommit.core.ref.RemoteUrl
import com.davils.kommit.testing.fixture
import io.kotest.core.spec.style.FunSpec
import io.kotest.engine.spec.tempdir
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import java.io.File

private const val README: String = "README.md"
private const val FIRST: String = "first"
private const val SECOND: String = "second"
private const val DRIVE: String = "=C:"

private fun withDrive(base: Environment): Environment = object : Environment {
    override val names: Set<String> get() = base.names + DRIVE

    override fun variable(name: String): String? = "C:\\".takeIf { name == DRIVE } ?: base.variable(name)
}

class HardeningIntegrationTest : FunSpec({
    val scope = CoroutineScope(Job())
    val trusting = isolatedGit(scope)
    val careful = isolatedGit(scope) { hooks = Hooks.Disabled }
    afterSpec { scope.cancel() }

    test("git starts while the environment holds the hidden variables of Windows") {
        val windows = isolatedGit(scope) { environment = withDrive(environment) }
        val repository = windows.fixture(tempdir().absolutePath) {
            file(path = README, text = FIRST)
            commit(FIRST)
        }

        val history = repository.log().value()
        history.map { commit -> commit.subject } shouldBe listOf(FIRST)
    }

    test("a failing pre-commit hook blocks a commit only while hooks are enabled") {
        val directory = tempdir().absolutePath
        trusting.fixture(directory) {
            file(path = README, text = FIRST)
            commit(FIRST)
        }
        val hook = File(directory, ".git/hooks/pre-commit")
        hook.writeText("#!/bin/sh\nexit 1\n")
        hook.setExecutable(true)
        val blocked = trusting.open(directory).value()
        val allowed = careful.open(directory).value()
        blocked.write(path = README, text = SECOND)
        blocked.addAll().value()

        blocked.commit(SECOND).isFailed() shouldBe true
        allowed.commit(SECOND).value()
        val history = allowed.log().value()
        history.map { commit -> commit.subject } shouldBe listOf(SECOND, FIRST)
    }

    test("a transport outside the allowed set is refused before git connects") {
        val local = isolatedGit(scope) { transports = setOf(Transport.Https) }
        val source = trusting.fixture(tempdir().absolutePath) {
            file(path = README, text = FIRST)
            commit(FIRST)
        }

        val target = File(tempdir(), "copy").absolutePath
        val cloned = local.clone(url = RemoteUrl("file://${source.root}"), directory = target)

        cloned.isFailed() shouldBe true
    }
})
