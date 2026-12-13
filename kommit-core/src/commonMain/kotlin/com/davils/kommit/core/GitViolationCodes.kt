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

import com.davils.kore.core.validation.violation.ViolationCode

/**
 * The codes that the validation of a [GitConfiguration] reports.
 *
 * Every code is a stable name in the `kommit` namespace.
 *
 * @since 1.0.0
 */
public object GitViolationCodes {
    /**
     * The executable is empty, too long, holds a NUL character or is neither a bare name nor an absolute path.
     *
     * @since 1.0.0
     */
    public val INVALID_EXECUTABLE: ViolationCode = ViolationCode("kommit.invalid-executable")

    /**
     * A timeout is not above zero or longer than the longest timeout of a command of `knot-process`.
     *
     * @since 1.0.0
     */
    public val INVALID_TIMEOUT: ViolationCode = ViolationCode("kommit.invalid-timeout")

    /**
     * The output limit lies outside 1 to the highest output limit of a command of `knot-process`.
     *
     * @since 1.0.0
     */
    public val INVALID_OUTPUT_LIMIT: ViolationCode = ViolationCode("kommit.invalid-output-limit")

    /**
     * The authorization is empty, longer than [GitLimits.MAX_URL_LENGTH] or holds a control character.
     *
     * @since 1.0.0
     */
    public val INVALID_AUTHORIZATION: ViolationCode = ViolationCode("kommit.invalid-authorization")

    /**
     * A count of a history query lies outside its limits.
     *
     * @since 1.0.0
     */
    public val INVALID_COUNT: ViolationCode = ViolationCode("kommit.invalid-count")

    /**
     * A text of a history query is empty, too long or holds a control character.
     *
     * @since 1.0.0
     */
    public val INVALID_TEXT: ViolationCode = ViolationCode("kommit.invalid-text")

    /**
     * The paths of a history query break their limits, or renames are followed without exactly one path.
     *
     * @since 1.0.0
     */
    public val INVALID_PATHS: ViolationCode = ViolationCode("kommit.invalid-paths")

    /**
     * A time span ends before it starts.
     *
     * @since 1.0.0
     */
    public val INVALID_SPAN: ViolationCode = ViolationCode("kommit.invalid-span")
}
