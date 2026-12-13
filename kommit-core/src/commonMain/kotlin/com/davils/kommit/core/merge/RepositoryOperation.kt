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

package com.davils.kommit.core.merge

/**
 * An operation of git that stopped half way, mostly at a conflict, and waits to be resumed or aborted, as
 * [Operations.current] reads it.
 *
 * @since 1.0.0
 */
public enum class RepositoryOperation {
    /**
     * A merge, by [com.davils.kommit.core.Repository.merge] or a pull that merges.
     *
     * @since 1.0.0
     */
    Merging,

    /**
     * A rebase, by [com.davils.kommit.core.Repository.rebase] or a pull that rebases.
     *
     * @since 1.0.0
     */
    Rebasing,

    /**
     * A cherry-pick, by [com.davils.kommit.core.Repository.cherryPick].
     *
     * @since 1.0.0
     */
    CherryPicking,

    /**
     * A revert, by [com.davils.kommit.core.Repository.revert].
     *
     * @since 1.0.0
     */
    Reverting,
}
