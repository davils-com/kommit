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

package com.davils.kommit.core.submodule

/**
 * How the working tree of a submodule relates to the commit the repository records for it.
 *
 * @since 1.0.0
 */
public enum class SubmoduleState(internal val code: Char) {
    /**
     * The submodule is not initialized: its working tree is empty.
     *
     * @since 1.0.0
     */
    Uninitialized('-'),

    /**
     * The submodule has the commit the repository records checked out.
     *
     * @since 1.0.0
     */
    Current(' '),

    /**
     * The submodule has another commit checked out than the one the repository records.
     *
     * @since 1.0.0
     */
    Modified('+'),

    /**
     * The commit of the submodule is part of an unresolved conflict.
     *
     * @since 1.0.0
     */
    Conflicted('U'),
}
