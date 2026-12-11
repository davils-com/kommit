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

import com.davils.knot.process.ProcessLauncher

/**
 * Creates the entry point of kommit: [Git] runs the installed git through [launcher].
 *
 * ```kotlin
 * val launcher = processLauncher(applicationScope, Dispatchers.IO) { name = "git" }
 * val git = git(launcher)
 * val repository = git.open("/srv/repository").getOrElse { failure -> return report(failure) }
 * val status = repository.status()
 * ```
 *
 * Every operation runs git once or a few times as a child process of [launcher], never through a shell, and returns
 * an [Outcome][com.davils.kore.core.outcome.Outcome] that holds the result or a [GitFailure]; expected failures are
 * never thrown. The first operation checks that git is at least [GitVersion.MINIMUM].
 *
 * kommit hardens what git runs with: it removes `GIT_DIR`, `GIT_WORK_TREE`, `GIT_INDEX_FILE`, `GIT_EXEC_PATH`,
 * `GIT_CONFIG_PARAMETERS` and the other variables that would redirect git from [GitBuilder.environment]; it sets
 * `LC_ALL=C`, `GIT_TERMINAL_PROMPT=0` so that git never waits for a password, `GIT_OPTIONAL_LOCKS=0` and
 * `GIT_LITERAL_PATHSPECS=1` so that paths are never read as patterns; and it forbids the `ext` transport and turns off
 * `core.fsmonitor`, which a repository could otherwise use to run a program of its own. Names, revisions and URLs are
 * value types that never start with `-`, and paths are passed after `--`, so no input is read as an option.
 *
 * @param launcher the launcher that starts git; its scope, its dispatcher and its telemetry apply.
 * @param block declares how git runs.
 * @return the entry point.
 * @throws com.davils.kore.core.validation.report.ValidationException if the declaration breaks a rule; the report lists
 * every problem with the codes of [GitViolationCodes].
 * @since 1.0.0
 */
public fun git(launcher: ProcessLauncher, block: GitBuilder.() -> Unit = {}): Git {
    val builder = GitBuilder()
    builder.block()
    return Git(configuration = builder.build(), launcher = launcher)
}
