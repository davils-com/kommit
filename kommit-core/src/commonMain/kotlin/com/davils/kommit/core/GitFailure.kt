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

import com.davils.knot.process.StartFailure

private const val HASH_FACTOR: Int = 31
private const val UNREADABLE: String = "unreadable"

/**
 * Why an operation of kommit failed. Every operation returns it inside an
 * [Outcome.Failure][com.davils.kore.core.outcome.Outcome.Failure] and never throws it.
 *
 * A failure that git reported keeps what git wrote as its detail, but no [toString] shows it: the error output of git
 * may name paths, remotes and URLs.
 *
 * @since 1.0.0
 */
public sealed interface GitFailure {
    /**
     * The directory is not inside a git repository.
     *
     * @since 1.0.0
     */
    public data object NotARepository : GitFailure

    /**
     * Git ran longer than its timeout and was ended.
     *
     * @since 1.0.0
     */
    public data object TimedOut : GitFailure

    /**
     * Git wrote more than the output limit and was ended.
     *
     * @since 1.0.0
     */
    public data object OutputExceeded : GitFailure

    /**
     * A commit found nothing staged.
     *
     * @since 1.0.0
     */
    public data object NothingToCommit : GitFailure

    /**
     * Git answered with output that kommit could not read; nothing was changed by reading it.
     *
     * @since 1.0.0
     */
    public data object Unreadable : GitFailure

    /**
     * No merge, rebase, cherry-pick or revert is in progress that could be aborted, resumed or skipped; a merge has
     * no step to skip either.
     *
     * @since 1.0.0
     */
    public data object NoOperationInProgress : GitFailure

    /**
     * Git did not start.
     *
     * @property reason why, such as [StartFailure.NotFound] when git is not installed on the `PATH`.
     * @since 1.0.0
     */
    public class NotStarted internal constructor(public val reason: StartFailure) : GitFailure {
        /**
         * Compares the reason.
         *
         * @param other the value to compare with.
         * @return whether [other] is an equal failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is NotStarted && reason == other.reason

        /**
         * Returns the hash of the reason.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = reason.hashCode()

        /**
         * Returns the reason.
         *
         * @return the failure.
         * @since 1.0.0
         */
        override fun toString(): String = "NotStarted($reason)"
    }

    /**
     * The installed git is older than [GitVersion.MINIMUM], or its version could not be read.
     *
     * @property found the version found, or `null` if it could not be read.
     * @since 1.0.0
     */
    public class UnsupportedVersion internal constructor(public val found: GitVersion?) : GitFailure {
        /**
         * Compares the version found.
         *
         * @param other the value to compare with.
         * @return whether [other] is an equal failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is UnsupportedVersion && found == other.found

        /**
         * Returns the hash of the version found.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = found.hashCode()

        /**
         * Returns the version found.
         *
         * @return the failure.
         * @since 1.0.0
         */
        override fun toString(): String = "UnsupportedVersion(${found ?: UNREADABLE})"
    }

    /**
     * The remote refused the credentials, or git had none and may not ask for them.
     *
     * @property detail what git wrote to its standard error, cut to [GitLimits.MAX_DETAIL_LENGTH] characters. It may
     * name paths and remotes; [toString] never shows it.
     * @since 1.0.0
     */
    public class AuthenticationFailed internal constructor(public val detail: String) : GitFailure {
        /**
         * Compares the detail.
         *
         * @param other the value to compare with.
         * @return whether [other] is an equal failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is AuthenticationFailed && detail == other.detail

        /**
         * Returns the hash of the detail.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = detail.hashCode()

        /**
         * Returns the kind of failure, never the detail.
         *
         * @return the failure.
         * @since 1.0.0
         */
        override fun toString(): String = "AuthenticationFailed"
    }

    /**
     * A revision, a branch, a tag or a path names nothing that exists.
     *
     * @property detail what git wrote to its standard error, cut to [GitLimits.MAX_DETAIL_LENGTH] characters. It may
     * name paths and remotes; [toString] never shows it.
     * @since 1.0.0
     */
    public class UnknownRevision internal constructor(public val detail: String) : GitFailure {
        /**
         * Compares the detail.
         *
         * @param other the value to compare with.
         * @return whether [other] is an equal failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is UnknownRevision && detail == other.detail

        /**
         * Returns the hash of the detail.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = detail.hashCode()

        /**
         * Returns the kind of failure, never the detail.
         *
         * @return the failure.
         * @since 1.0.0
         */
        override fun toString(): String = "UnknownRevision"
    }

    /**
     * A branch, a tag, a remote or a directory to create exists already.
     *
     * @property detail what git wrote to its standard error, cut to [GitLimits.MAX_DETAIL_LENGTH] characters. It may
     * name paths and remotes; [toString] never shows it.
     * @since 1.0.0
     */
    public class AlreadyExists internal constructor(public val detail: String) : GitFailure {
        /**
         * Compares the detail.
         *
         * @param other the value to compare with.
         * @return whether [other] is an equal failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is AlreadyExists && detail == other.detail

        /**
         * Returns the hash of the detail.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = detail.hashCode()

        /**
         * Returns the kind of failure, never the detail.
         *
         * @return the failure.
         * @since 1.0.0
         */
        override fun toString(): String = "AlreadyExists"
    }

    /**
     * The operation would overwrite local changes or ran into a merge conflict, or a pull cannot fast-forward.
     *
     * @property detail what git wrote to its standard error, cut to [GitLimits.MAX_DETAIL_LENGTH] characters. It may
     * name paths and remotes; [toString] never shows it.
     * @since 1.0.0
     */
    public class Conflict internal constructor(public val detail: String) : GitFailure {
        /**
         * Compares the detail.
         *
         * @param other the value to compare with.
         * @return whether [other] is an equal failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Conflict && detail == other.detail

        /**
         * Returns the hash of the detail.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = detail.hashCode()

        /**
         * Returns the kind of failure, never the detail.
         *
         * @return the failure.
         * @since 1.0.0
         */
        override fun toString(): String = "Conflict"
    }

    /**
     * The remote rejected a push.
     *
     * @property refs the refs of the remote it rejected, such as `refs/heads/main`.
     * @since 1.0.0
     */
    public class Rejected internal constructor(public val refs: List<String>) : GitFailure {
        /**
         * Compares the refs.
         *
         * @param other the value to compare with.
         * @return whether [other] is an equal failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean = other is Rejected && refs == other.refs

        /**
         * Returns the hash of the refs.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = refs.hashCode()

        /**
         * Returns the number of refs, never their names.
         *
         * @return the failure.
         * @since 1.0.0
         */
        override fun toString(): String = "Rejected(refs=${refs.size})"
    }

    /**
     * Git failed for a reason kommit does not tell apart.
     *
     * @property exitCode the exit code of git.
     * @property detail what git wrote to its standard error, cut to [GitLimits.MAX_DETAIL_LENGTH] characters. It may
     * name paths and remotes; [toString] never shows it.
     * @since 1.0.0
     */
    public class Failed internal constructor(public val exitCode: Int, public val detail: String) : GitFailure {
        /**
         * Compares the exit code and the detail.
         *
         * @param other the value to compare with.
         * @return whether [other] is an equal failure.
         * @since 1.0.0
         */
        override fun equals(other: Any?): Boolean =
            other is Failed && exitCode == other.exitCode && detail == other.detail

        /**
         * Returns the hash of the exit code and the detail.
         *
         * @return the hash code.
         * @since 1.0.0
         */
        override fun hashCode(): Int = HASH_FACTOR * exitCode + detail.hashCode()

        /**
         * Returns the exit code, never the detail.
         *
         * @return the failure.
         * @since 1.0.0
         */
        override fun toString(): String = "Failed(exitCode=$exitCode)"
    }
}
