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
 * How [Remotes.pull][com.davils.kommit.core.ref.Remotes.pull] joins the fetched branch with the local one.
 *
 * @since 1.0.0
 */
public enum class PullStrategy {
    /**
     * Only a fast-forward; a branch that diverged fails as [GitFailure.Conflict].
     *
     * @since 1.0.0
     */
    FastForwardOnly,

    /**
     * A merge commit where the branches diverged.
     *
     * @since 1.0.0
     */
    Merge,

    /**
     * The local commits are replayed on top of the fetched branch.
     *
     * @since 1.0.0
     */
    Rebase,
}
