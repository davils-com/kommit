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
 * How the two sides of a merge disagree about a file, as git reports it for an unmerged path.
 *
 * @property code the two letters of `git status` for the conflict, such as `UU`.
 * @since 1.0.0
 */
public enum class ConflictKind(public val code: String) {
    /**
     * Both sides changed the file.
     *
     * @since 1.0.0
     */
    BothModified("UU"),

    /**
     * Both sides added a file at the path.
     *
     * @since 1.0.0
     */
    BothAdded("AA"),

    /**
     * Both sides deleted the file, mostly after a rename on both sides.
     *
     * @since 1.0.0
     */
    BothDeleted("DD"),

    /**
     * The current branch added the file, the other side does not know it.
     *
     * @since 1.0.0
     */
    AddedByUs("AU"),

    /**
     * The other side added the file, the current branch does not know it.
     *
     * @since 1.0.0
     */
    AddedByThem("UA"),

    /**
     * The current branch deleted the file, the other side changed it.
     *
     * @since 1.0.0
     */
    DeletedByUs("DU"),

    /**
     * The other side deleted the file, the current branch changed it.
     *
     * @since 1.0.0
     */
    DeletedByThem("UD"),
}
