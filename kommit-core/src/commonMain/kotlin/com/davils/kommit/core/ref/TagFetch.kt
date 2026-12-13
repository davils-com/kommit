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

package com.davils.kommit.core.ref

/**
 * Which tags [Remotes.fetch] brings along.
 *
 * @since 1.0.0
 */
public enum class TagFetch(internal val options: List<String>) {
    /**
     * The tags that point into the history fetched, as git does by default.
     *
     * @since 1.0.0
     */
    Following(emptyList()),

    /**
     * Every tag of the remote.
     *
     * @since 1.0.0
     */
    All(listOf("--tags")),

    /**
     * No tag.
     *
     * @since 1.0.0
     */
    None(listOf("--no-tags")),
}
