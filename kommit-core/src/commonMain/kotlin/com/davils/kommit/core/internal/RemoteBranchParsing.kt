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

import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.ref.RemoteBranch
import com.davils.kommit.core.ref.RemoteName

internal const val REMOTE_BRANCH_FORMAT: String = "--format=%(refname)%00%(objectname)%00%(symref)"
internal const val REMOTE_BRANCHES: String = "refs/remotes/"

private const val REMOTE_BRANCH_FIELDS: Int = 3
private const val SLASH: Char = '/'

internal fun parseRemoteBranches(output: String): List<RemoteBranch>? {
    val direct = linesOf(output).filterNot(::isSymbolic)
    return allOrNull(direct, ::remoteBranchOf)
}

private fun isSymbolic(line: String): Boolean {
    val target = line.split(NUL).getOrNull(2)
    return !target.isNullOrEmpty()
}

private fun remoteBranchOf(line: String): RemoteBranch? {
    val fields = line.split(NUL)
    val short = fields.first().removePrefix(REMOTE_BRANCHES)
    val remote = RemoteName.parseOrNull(short.substringBefore(SLASH))
    val name = RefName.parseOrNull(short.substringAfter(SLASH, missingDelimiterValue = ""))
    val head = fields.getOrNull(1)?.let(ObjectId::parseOrNull)
    val isNamed = remote != null && name != null
    if (fields.size != REMOTE_BRANCH_FIELDS || !isNamed || head == null) return null
    return RemoteBranch(remote = remote, name = name, head = head)
}
