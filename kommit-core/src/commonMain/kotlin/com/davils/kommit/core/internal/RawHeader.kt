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

package com.davils.kommit.core.internal

import com.davils.kommit.core.diff.ChangeKind
import com.davils.kommit.core.diff.FileMode
import com.davils.kommit.core.ref.ObjectId

internal class RawHeader(
    val kind: ChangeKind,
    val isCombined: Boolean,
    val similarity: Int?,
    val oldMode: FileMode?,
    val newMode: FileMode?,
    val oldId: ObjectId?,
    val newId: ObjectId?,
) {
    val pathCount: Int get() = 2.takeIf { kind == ChangeKind.Renamed || kind == ChangeKind.Copied } ?: 1

    fun recordOf(paths: List<String>): RawRecord = RawRecord(
        kind = kind,
        isCombined = isCombined,
        similarity = similarity,
        oldMode = oldMode,
        newMode = newMode,
        oldId = oldId,
        newId = newId,
        path = paths.last(),
        previousPath = paths.first().takeIf { paths.size > 1 },
    )
}
