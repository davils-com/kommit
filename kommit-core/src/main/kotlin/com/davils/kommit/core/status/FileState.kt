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

package com.davils.kommit.core.status

/**
 * How a file in the index or in the working tree differs from what it is compared with.
 *
 * @since 1.0.0
 */
public enum class FileState {
    /**
     * It does not differ.
     *
     * @since 1.0.0
     */
    Unmodified,

    /**
     * Its content changed.
     *
     * @since 1.0.0
     */
    Modified,

    /**
     * It changed its type, such as from a file to a symbolic link.
     *
     * @since 1.0.0
     */
    TypeChanged,

    /**
     * It is new.
     *
     * @since 1.0.0
     */
    Added,

    /**
     * It was deleted.
     *
     * @since 1.0.0
     */
    Deleted,

    /**
     * It was renamed, see [StatusEntry.previousPath].
     *
     * @since 1.0.0
     */
    Renamed,

    /**
     * It was copied, see [StatusEntry.previousPath].
     *
     * @since 1.0.0
     */
    Copied,

    /**
     * It is in a merge conflict.
     *
     * @since 1.0.0
     */
    Unmerged,

    /**
     * Git does not track it yet.
     *
     * @since 1.0.0
     */
    Untracked,
}
