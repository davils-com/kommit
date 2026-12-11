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

package com.davils.kommit.core.fixture

import com.davils.kommit.core.GitVersion
import com.davils.kommit.core.history.Identity
import com.davils.kommit.core.ref.ObjectId
import com.davils.kommit.core.ref.RefName
import com.davils.kommit.core.status.BranchState
import com.davils.kommit.core.status.FileState
import com.davils.kommit.core.status.StatusEntry
import kotlin.time.Instant

const val ADA: String = "Ada"
const val ADA_EMAIL: String = "ada@example.com"
const val SECRET_URL: String = "https://user:secret@example.com/a.git"
const val MAJOR: Int = 2
const val MINOR: Int = 47
const val PATCH: Int = 1
val ID: ObjectId = ObjectId("1111111111111111111111111111111111111111")
val MAIN: RefName = RefName("main")
val CURRENT_VERSION: GitVersion = GitVersion(major = MAJOR, minor = MINOR, patch = PATCH)
val OLD_VERSION: GitVersion = GitVersion(major = MAJOR, minor = 30, patch = 0)

fun identity(name: String = ADA, email: String = ADA_EMAIL): Identity =
    Identity(name = name, email = email, at = Instant.fromEpochSeconds(1))

fun entry(path: String, state: FileState = FileState.Modified): StatusEntry =
    StatusEntry(path = path, previousPath = null, staged = state, unstaged = state)

fun branchState(head: ObjectId? = null, branch: RefName? = null, upstream: String? = null): BranchState =
    BranchState(head = head, branch = branch, upstream = upstream, ahead = 0, behind = 0)
