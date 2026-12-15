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

package com.davils.kommit.core.internal

import com.davils.knot.environment.Environment

private const val ASSIGNMENT: Char = '='

internal class PassableEnvironment(private val base: Environment) : Environment {
    override val names: Set<String>
        get() = base.names.filterNot(::holdsAssignment).toSet()

    override fun variable(name: String): String? = base.variable(name).takeIf { !holdsAssignment(name) }

    override fun toString(): String = base.toString()

    private fun holdsAssignment(name: String): Boolean = ASSIGNMENT in name
}
