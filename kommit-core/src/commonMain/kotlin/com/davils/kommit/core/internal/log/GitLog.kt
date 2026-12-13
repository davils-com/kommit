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
import com.davils.kommit.core.GitVersion
import com.davils.kore.kheck.LogLevel
import com.davils.kore.kheck.Logger
import kotlin.time.Duration

private const val CHILD: String = "git"
private const val VERSION_SUPPORTED: String = "The installed git was checked and is supported"
private const val VERSION_REFUSED: String = "The installed git cannot be used"
private const val COMPLETED: String = "A git command completed"
private const val FAILED: String = "A git command failed"
private const val PROGRESS_FAILED: String = "A progress callback of the application failed"

internal class GitLog(val writer: LogWriter) {
    val logger: Logger = writer.child(CHILD)

    fun supported(version: GitVersion) {
        writer.write(logger, LogLevel.Info) {
            field(name = VERSION_KEY, value = version.toString())
            field(name = MINIMUM_VERSION_KEY, value = GitVersion.MINIMUM.toString())
            VERSION_SUPPORTED
        }
    }

    fun refused(failure: GitFailure) {
        writer.write(logger, LogLevel.Error) {
            failureFields(failure)
            field(name = MINIMUM_VERSION_KEY, value = GitVersion.MINIMUM.toString())
            VERSION_REFUSED
        }
    }

    fun completed(command: String, exitCode: Int, elapsed: Duration) {
        writer.write(logger, LogLevel.Debug) {
            field(name = COMMAND_KEY, value = command)
            field(name = EXIT_CODE_KEY, value = exitCode)
            duration(name = ELAPSED_KEY, value = elapsed)
            COMPLETED
        }
    }

    fun failed(command: String, failure: GitFailure, elapsed: Duration) {
        writer.write(logger, levelOf(failure)) {
            field(name = COMMAND_KEY, value = command)
            failureFields(failure)
            duration(name = ELAPSED_KEY, value = elapsed)
            FAILED
        }
    }

    fun progressFailed(command: String) {
        writer.write(logger, LogLevel.Warn) {
            field(name = COMMAND_KEY, value = command)
            PROGRESS_FAILED
        }
    }
}
