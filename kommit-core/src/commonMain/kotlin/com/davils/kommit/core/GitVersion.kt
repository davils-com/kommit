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
 * The version of a git installation, such as `2.47.1`, as [Git.version] reads it.
 *
 * Versions compare by major, then minor, then patch. Vendor suffixes such as `.windows.1` or `(Apple Git-146)` are
 * not kept.
 *
 * @property major the major version.
 * @property minor the minor version.
 * @property patch the patch version.
 * @since 1.0.0
 */
public class GitVersion internal constructor(public val major: Int, public val minor: Int, public val patch: Int) :
    Comparable<GitVersion> {
    /**
     * Compares by major, then minor, then patch.
     *
     * @param other the version to compare with.
     * @return a negative number, zero or a positive number as this version is older, equal or newer.
     * @since 1.0.0
     */
    override fun compareTo(other: GitVersion): Int =
        compareValuesBy(a = this, b = other, GitVersion::major, GitVersion::minor, GitVersion::patch)

    /**
     * Compares the major, minor and patch versions.
     *
     * @param other the value to compare with.
     * @return whether [other] is the same version.
     * @since 1.0.0
     */
    override fun equals(other: Any?): Boolean =
        other is GitVersion && major == other.major && minor == other.minor && patch == other.patch

    /**
     * Returns the hash of the version.
     *
     * @return the hash code.
     * @since 1.0.0
     */
    override fun hashCode(): Int = listOf(major, minor, patch).hashCode()

    /**
     * Returns the version, such as `2.47.1`.
     *
     * @return the version.
     * @since 1.0.0
     */
    override fun toString(): String = "$major.$minor.$patch"

    /**
     * The oldest version kommit runs with.
     *
     * @since 1.0.0
     */
    public companion object {
        /**
         * Git 2.38.0, the oldest version kommit runs with: every option kommit passes exists in it.
         *
         * @since 1.0.0
         */
        public val MINIMUM: GitVersion = GitVersion(major = 2, minor = 38, patch = 0)
    }
}
