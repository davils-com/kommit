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

package com.davils.kommit.testing

import com.davils.knot.environment.Environment
import com.davils.knot.environment.environment
import com.davils.knot.process.processLauncher
import com.davils.kommit.core.Git
import com.davils.kommit.core.GitBuilder
import com.davils.kommit.core.git
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope

/**
 * A [Git] for tests that runs the installed git apart from the configuration of the user.
 *
 * Git reads neither the global nor the system configuration, so the aliases, hooks, signing keys and credential
 * helpers of the person running the tests never change a result; everything else of the environment is kept so that
 * git is found. Never on a production class path.
 *
 * @since 1.0.0
 */
public object TestGit {
    private const val EMPTY_CONFIGURATION: String = "/dev/null"

    /**
     * Creates a [Git] whose processes run in [scope].
     *
     * @param scope the scope the processes of git run in.
     * @param dispatcher the dispatcher that reads their streams, one made for blocking work such as `Dispatchers.IO`.
     * @param configure further settings of the git, such as [GitBuilder.hooks]; the environment is set before.
     * @return the git.
     * @since 1.0.0
     */
    public fun create(
        scope: CoroutineScope,
        dispatcher: CoroutineDispatcher,
        configure: GitBuilder.() -> Unit = {},
    ): Git {
        val launcher = processLauncher(scope, dispatcher) { name = "kommit-test" }
        return git(launcher) {
            environment = isolated()
            configure()
        }
    }

    private fun isolated(): Environment = environment(Environment.SYSTEM) {
        variable(name = "GIT_CONFIG_GLOBAL", value = EMPTY_CONFIGURATION)
        variable(name = "GIT_CONFIG_NOSYSTEM", value = "1")
    }
}
