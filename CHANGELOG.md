# Changelog

All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## 1.0.0 - 2026-12-11

The first version of kommit: the git library of Davils as an open source library under the Apache License 2.0, for
Kotlin on the JVM, built with Kreate 5.7.1 and Gradle 9.9.3 on Kore 3.2.0 and Knot 3.1.0 and published to
`https://repo.davils.com`. It runs the git installed on the machine, 2.38.0 or newer, through `knot-process`.

### Added

- **`kommit-core`**: `git(launcher) { }` and `Git` to read the version of git and to open, create and clone
  repositories; `Repository` with status, staging, removing, committing, resolving, history, diffs with renames and
  the stash; `Branches`, `Tags`, `Remotes` with fetch, pull and push, and `RepositoryConfig`; the value types
  `ObjectId`, `RefName`, `RemoteName`, `Revision`, `RemoteUrl`, `ConfigKey` and `Signature` checked by hand-written
  scanners; every result as an `Outcome` of Kore with a `GitFailure`; `GitLimits`. Git runs without a shell, with a
  hardened environment, the `ext` transport forbidden, `core.fsmonitor` off and the authorization outside its
  arguments.
- **`kommit-testing`**: `TestGit`, a git apart from the global and system configuration, and `fixture { }`, real
  temporary repositories with files, commits, branches and tags.
- **`kommit-bom`**: the bill of materials.
