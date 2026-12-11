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
 * What a push did to a ref of the remote.
 *
 * @since 1.0.0
 */
public enum class UpdateStatus {
    /**
     * The ref moved forward.
     *
     * @since 1.0.0
     */
    FastForward,

    /**
     * The ref was overwritten by a forced update.
     *
     * @since 1.0.0
     */
    Forced,

    /**
     * The ref was deleted.
     *
     * @since 1.0.0
     */
    Deleted,

    /**
     * The ref is new.
     *
     * @since 1.0.0
     */
    Created,

    /**
     * The remote refused the update, such as because it is not a fast-forward.
     *
     * @since 1.0.0
     */
    Rejected,

    /**
     * The ref already pointed to what was pushed.
     *
     * @since 1.0.0
     */
    UpToDate,
}
