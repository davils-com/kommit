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

package com.davils.kommit.core.diff

/**
 * How a diff treats changes of whitespace.
 *
 * @since 1.0.0
 */
public enum class Whitespace(internal val options: List<String>) {
    /**
     * Every change of whitespace counts.
     *
     * @since 1.0.0
     */
    Exact(emptyList()),

    /**
     * Whitespace at the end of a line is ignored.
     *
     * @since 1.0.0
     */
    IgnoreAtEndOfLine(listOf("--ignore-space-at-eol")),

    /**
     * Changes in the amount of whitespace are ignored.
     *
     * @since 1.0.0
     */
    IgnoreChange(listOf("--ignore-space-change")),

    /**
     * All whitespace is ignored.
     *
     * @since 1.0.0
     */
    IgnoreAll(listOf("--ignore-all-space")),
}
