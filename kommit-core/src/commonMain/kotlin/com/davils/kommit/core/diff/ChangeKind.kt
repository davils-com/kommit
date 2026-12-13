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
 * How a file changed, as git reports it in a [FilePatch].
 *
 * @since 1.0.0
 */
public enum class ChangeKind(internal val code: Char) {
    /**
     * The file is new.
     *
     * @since 1.0.0
     */
    Added('A'),

    /**
     * The file is a copy of another file.
     *
     * @since 1.0.0
     */
    Copied('C'),

    /**
     * The file is gone.
     *
     * @since 1.0.0
     */
    Deleted('D'),

    /**
     * The content or the mode of the file changed.
     *
     * @since 1.0.0
     */
    Modified('M'),

    /**
     * The file moved from another path, perhaps with changes.
     *
     * @since 1.0.0
     */
    Renamed('R'),

    /**
     * The file changed its type, such as from a regular file to a symbolic link.
     *
     * @since 1.0.0
     */
    TypeChanged('T'),

    /**
     * The file has a conflict that is not resolved yet; it has no hunks.
     *
     * @since 1.0.0
     */
    Unmerged('U'),
}
