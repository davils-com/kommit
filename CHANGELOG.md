# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## 1.0.0 - 2026-12-11

The first version of kommit: the git library of Davils as an open source library under the Apache License 2.0, for
Kotlin Multiplatform on `jvm`, `linuxX64`, `macosArm64` and `mingwX64`, built with Kotlin 2.5.0, Kreate 5.10.1 and
Gradle 9.9.4 on Kore 3.4.1 and Knot 4.0.0 and published to `https://repo.davils.com`. It runs the git installed on
the machine, 2.38.0 or newer, through `knot-process`, and logs through `kore-kheck`.

### Added

- **`kommit-core`**: `git(launcher) { }` and `Git` to read the version of git and to open, create and clone
  repositories; `Repository` with status, staging, removing, committing, resolving, history, diffs with renames and
  the stash; `Branches`, `Tags`, `Remotes` with fetch, pull and push, and `RepositoryConfig`; the value types
  `ObjectId`, `RefName`, `RemoteName`, `Revision`, `RemoteUrl`, `ConfigKey` and `Signature` checked by hand-written
  scanners; every result as an `Outcome` of Kore with a `GitFailure`; `GitLimits`. Git runs without a shell, with a
  hardened environment, the `ext` transport forbidden, `core.fsmonitor` off and the authorization outside its
  arguments. `GitBuilder.logging { }` with `GitLogging` and `GitLoggingBuilder` writes structured records of the
  version check and of every command to a `Logger` of `kore-kheck`, without arguments, paths, URLs, the
  authorization or the output of git.
- **`kommit-testing`**: `TestGit`, a git apart from the global and system configuration, and `fixture { }`, real
  temporary repositories with files, commits, branches and tags; `FixtureBuilder.file` returns a `kotlinx.io` path.
- **`kommit-bom`**: the bill of materials.
