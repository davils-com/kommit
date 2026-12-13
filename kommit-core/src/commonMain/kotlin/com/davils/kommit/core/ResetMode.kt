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

/**
 * What [Repository.reset] resets besides the current branch.
 *
 * @since 1.0.0
 */
public enum class ResetMode(internal val option: String) {
    /**
     * Only the branch; the index and the working tree keep their changes, which then show as staged.
     *
     * @since 1.0.0
     */
    Soft("--soft"),

    /**
     * The branch and the index; the working tree keeps its changes, which then show as not staged.
     *
     * @since 1.0.0
     */
    Mixed("--mixed"),

    /**
     * The branch, the index and the working tree; every change to tracked files is lost.
     *
     * @since 1.0.0
     */
    Hard("--hard"),

    /**
     * The branch, the index and the files that differ between the commits; fails as [GitFailure.Conflict] instead of
     * dropping a local change.
     *
     * @since 1.0.0
     */
    Keep("--keep"),
}
