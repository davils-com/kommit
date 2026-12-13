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
 * The mode git records for a file.
 *
 * @since 1.0.0
 */
public enum class FileMode(internal val code: String) {
    /**
     * A regular file.
     *
     * @since 1.0.0
     */
    Regular("100644"),

    /**
     * An executable file.
     *
     * @since 1.0.0
     */
    Executable("100755"),

    /**
     * A symbolic link, whose content is its target.
     *
     * @since 1.0.0
     */
    Symlink("120000"),

    /**
     * A submodule, whose content is the commit it points to.
     *
     * @since 1.0.0
     */
    Submodule("160000"),
}
