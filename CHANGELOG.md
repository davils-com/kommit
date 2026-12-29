# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## 1.0.1 - 2026-12-29

### Changed

- **kommit builds on Kore 3.5.0, kollect 3.1.0, knot 4.0.1, Kreate 5.12.2 and the pipeline of kotlin-workflow 2.2.0.**
  The JVM variants of every module now declare `org.gradle.jvm.version` 25, so Gradle refuses kommit on an older JDK
  when it resolves the dependencies and not at run time.

### Fixed

- **`kommit-bom` manages the `-jvm` artifact of every module**, such as `com.davils:kommit-core-jvm`, so a Maven build
  that imports it needs no version of its own for them.
- Reading the text of a file and a quoted path no longer turns a fatal error of the JVM, such as an
  `OutOfMemoryError`, into an unreadable content; it reaches the caller.

## 1.0.0 - 2026-12-15

The first version of kommit: the git library of Davils as an open source library under the Apache License 2.0, for
Kotlin Multiplatform on `jvm`, `linuxX64`, `macosArm64` and `mingwX64`, built with Kotlin 2.5.0, Kreate 5.10.1 and
Gradle 9.9.4 on Kore 3.4.1 and Knot 4.0.0 and published to `https://repo.davils.com`. It runs the git installed on
the machine, 2.38.0 or newer, through `knot-process`, and logs through `kore-kheck`.

### Added

- **`kommit-core`**: `git(launcher) { }` and `Git` to read the version of git and to open, create and clone
  repositories. The value types `ObjectId`, `RefName`, `RemoteName`, `Revision`, `RemoteUrl`, `ConfigKey` and
  `Signature` are checked by hand-written scanners. Every result is an `Outcome` of Kore with a `GitFailure`, and the
  limits live in `GitLimits`.
  - **Repository:** status with conflicts, staging, removing, moving, committing, `reset`, `restore`, `clean`, a
    detached `checkout`, `merge`, `rebase`, `cherryPick` and `revert`, all returning a `MergeResult` in which a
    conflict is a value. `operations` reports a merge, rebase, cherry-pick, revert, bisect or mailbox in progress and
    aborts, resumes or skips it.
  - **History:** `LogQuery` with ranges, paging, dates, author, first parent, merges, paths and renames; a streamed
    history as a `Flow`; merge bases, ancestry, ahead and behind counts, `describe` and `blame`.
  - **Diffs and contents:** the numstat `diff`, and `patch { }` and `changes(commit)` with every file, rename, mode,
    object id, binary marker and hunk. `contents` reads a file of a revision as bytes or as strict UTF-8 text.
  - **Branches, tags and remotes:** remote-tracking branches, the current branch, renaming and upstreams; annotated
    tags with tagger and message. `fetch`, `pull` and `push` have tag policies and an `onProgress` callback, and
    `listRemote`, `pushTag`, `deleteRemoteBranch`, `setUrl` and `rename` are available. `clone` takes `CloneOptions`:
    branch, depth, single branch, partial clone filter, recursive submodules and progress.
  - **Stash, submodules and worktrees:** `stashes` saves with a message through the standard input, lists, applies,
    pops, drops and clears. `submodules` lists and updates. `worktrees` lists, adds, removes and prunes.
  - **Hardening:** git runs without a shell and never waits for a person: no editor, no pager, no password prompt
    and no SSH passphrase dialog. The `ext` transport is forbidden, `core.fsmonitor` is off, and the authorization
    stays outside the arguments. `GitBuilder` sets `hooks`, `signing` and `transports`.
  - **Observability:** `GitBuilder.logging { }` writes structured records through `kore-kheck`, and
    `GitBuilder.metrics { }` records the duration and the failures of every command into a kollect `MeterRegistry`.
    Neither carries arguments, paths, URLs, the authorization or the output of git.
- **`kommit-testing`**: `TestGit`, a git apart from the global and system configuration. `fixture { }` builds real
  temporary repositories with files, commits, branches, lightweight and annotated tags, merges, real merge conflicts,
  remotes and stash entries. `FixtureBuilder.file` returns a `kotlinx.io` path.
- **`kommit-bom`**: the bill of materials.
