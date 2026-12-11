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

import com.davils.kommit.core.internal.END_OF_OPTIONS
import com.davils.kommit.core.internal.MISSING_EXIT_CODE
import com.davils.kommit.core.internal.NUL
import com.davils.kommit.core.internal.RepositoryCalls
import com.davils.kommit.core.internal.UNSET_EXIT_CODE
import com.davils.kore.core.outcome.Outcome
import com.davils.kore.core.outcome.map

private const val CONFIG: String = "config"
private const val LOCAL: String = "--local"
private const val VALUE_MESSAGE: String =
    "A configuration value is at most ${GitLimits.MAX_CONFIG_VALUE_LENGTH} characters without NUL"

/**
 * The configuration of one [Repository], its `.git/config`: reading, setting and removing values. The configuration
 * of the user and of the system is never changed.
 *
 * It is thread-safe; every operation suspends while git runs.
 *
 * @since 1.0.0
 */
public class RepositoryConfig internal constructor(private val calls: RepositoryCalls) {
    /**
     * Reads the value of [key].
     *
     * @param key the key.
     * @return the value, or `null` if it is not set in the repository.
     * @since 1.0.0
     */
    public suspend fun get(key: ConfigKey): Outcome<String?, GitFailure> {
        val read = calls.run(listOf(CONFIG, LOCAL, "-z", "--get", key.value), accepted = setOf(MISSING_EXIT_CODE))
        return read.map { output -> output.output.substringBefore(NUL).takeIf { output.exitCode == 0 } }
    }

    /**
     * Sets [key] to [value].
     *
     * @param key the key.
     * @param value the value, at most [GitLimits.MAX_CONFIG_VALUE_LENGTH] characters without NUL.
     * @return nothing, or why it failed.
     * @throws IllegalArgumentException if [value] breaks its rules.
     * @since 1.0.0
     */
    public suspend fun set(key: ConfigKey, value: String): Outcome<Unit, GitFailure> {
        require(value.length <= GitLimits.MAX_CONFIG_VALUE_LENGTH && NUL !in value) { VALUE_MESSAGE }
        return calls.change(listOf(CONFIG, LOCAL, END_OF_OPTIONS, key.value, value))
    }

    /**
     * Removes every value of [key]; a key that is not set is no failure.
     *
     * @param key the key.
     * @return nothing, or why it failed.
     * @since 1.0.0
     */
    public suspend fun unset(key: ConfigKey): Outcome<Unit, GitFailure> {
        val removed = calls.run(listOf(CONFIG, LOCAL, "--unset-all", key.value), accepted = setOf(UNSET_EXIT_CODE))
        return removed.map { }
    }

    /**
     * Returns the name of the type.
     *
     * @return `RepositoryConfig`.
     * @since 1.0.0
     */
    override fun toString(): String = "RepositoryConfig"
}
