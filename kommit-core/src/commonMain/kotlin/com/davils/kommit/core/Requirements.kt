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

import com.davils.kommit.core.internal.NUL

private const val PATHS_MESSAGE: String = "At most ${GitLimits.MAX_PATHS} paths of 1 to ${GitLimits.MAX_PATH_LENGTH} " +
    "characters without NUL"
private const val COMMITS_MESSAGE: String = "Between 1 and ${GitLimits.MAX_COMMITS_PER_OPERATION} commits"
private const val MESSAGE_MESSAGE: String = "A message is 1 to ${GitLimits.MAX_MESSAGE_LENGTH} characters without NUL"

internal fun requirePaths(paths: List<String>, isEmptyAllowed: Boolean = false) {
    val isSized = paths.size <= GitLimits.MAX_PATHS && (isEmptyAllowed || paths.isNotEmpty())
    require(isSized && paths.all(::isValidPath)) { PATHS_MESSAGE }
}

internal fun requireMessage(message: String) {
    require(isBounded(message, GitLimits.MAX_MESSAGE_LENGTH) && NUL !in message) { MESSAGE_MESSAGE }
}

internal fun requireCommits(commits: List<Any>) {
    require(commits.size in 1..GitLimits.MAX_COMMITS_PER_OPERATION) { COMMITS_MESSAGE }
}
