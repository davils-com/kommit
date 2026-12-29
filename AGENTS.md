# AGENTS.md

Binding rules for every agent and every person working in this repository. kommit is the git library of Davils: typed
Kotlin access to repositories, status, history, patches and contents, branches, tags, remotes, fetch, pull and push,
merges and their conflicts, the stash, submodules, worktrees and configuration, over the git installed on the machine, for Kotlin on the JVM and on Kotlin/Native, built on
[Kore](https://github.com/davils-com/kore) and [Knot](https://github.com/davils-com/knot), with structured logs through
`kore-kheck`, the logging API of Kore that [kheck](https://github.com/davils-com/kheck) implements. It is published
under the Apache License 2.0 and is built to the standard it is used for, with security first.

## Repository

| Module | Artifact | Purpose |
|---|---|---|
| `kommit-core` | `com.davils:kommit-core` | `git { }`, `Git`, `Repository` and its groups (`branches`, `tags`, `remotes`, `config`, `history`, `contents`, `operations`, `stashes`, `submodules`, `worktrees`), the packages `diff`, `history`, `merge`, `ref`, `stash`, `status`, `submodule`, `transfer`, `worktree`, `log` and `metrics`, the value types, the results and failures, and the hand-written readers of the output of git |
| `kommit-testing` | `com.davils:kommit-testing` | Test support: `TestGit`, a git apart from the configuration of the user, and `fixture { }`, real temporary repositories with files, commits, branches, tags, merges, conflicts, remotes and stash entries; never on a production class path |
| `kommit-bom` | `com.davils:kommit-bom` | The bill of materials of every module and of its `-jvm` artifact for Maven; `kommitBomCheck` compares the POM with the modules |
| `build-logic` | - | One convention plugin per Kreate concern, composed by `kommit.host-library` for a library module, `kommit.bom` for the BOM and `kommit.root` for the root project; they hold nothing but `plugins { }` and `kreate { }` |

The root package of a module is `com.davils.kommit.<module without kommit->`, such as `com.davils.kommit.core`, and its
Java module, named as `Automatic-Module-Name`, has the same name. kommit is new code, not a port. It runs git through
the `ProcessLauncher` of `knot-process`, which starts it without a shell, bounds its time and its output and ends its
whole process tree; kommit starts no process itself. The command lines, the environment and the readers of the output
live in the `internal` package of `kommit-core`; nothing outside the module reaches them.

## Targets

Every library module is Kotlin Multiplatform with the targets `jvm`, `linuxX64`, `macosArm64` and `mingwX64`, as
`knot-process` is. There is no `wasmJs` target, because a browser or a web worker has no child processes. Git must be
installed, at least version 2.38.0 (`GitVersion.MINIMUM`); the first operation of a `Git` checks it once.

- Code lives in `src/commonMain/kotlin`. kommit needs no platform code of its own: the platforms differ only in how
  `knot-process` starts git. Should a difference appear, it lives in `src/jvmAndNativeMain/kotlin` or a leaf source
  set behind an `internal expect fun`, as in Knot; kommit declares no `expect` or `actual` class.
- Files are read and written through `kotlinx-io`, never `java.io` or `java.nio`, outside the JVM test source sets.

## Verify

```bash
./gradlew check
```

Nothing is done until it is green: compilation with warnings as errors, Detekt with the Kreate rule set and
`allRules` over main and test sources, the unit tests on the JVM and on the native target of the host, the
integration tests against the installed git on the JVM, Kover at 97 % of lines, branches and instructions, the API
and semver check, the license header and changelog checks, every Trivy scan, the standards audit and the assurance
gate. `check` needs the network and git. The build runs on JDK 25.

A change kommit needs from Kore or Knot is tried across the repositories without a release: `./gradlew
kreateLocalPublish` in the producer, then an ordinary build here, which announces what it substitutes. Neither
repository is edited; `kreateLocalClean` ends it and `./gradlew kreateLocalStatus` diagnoses the setup. Locks and
the verification metadata are never written while local mode is on, and CI never sees a local build. The change is
released there first, and kommit moves to that release.

## Code rules

The rules of Kore apply unchanged; the most important ones:

- **License header first**, byte for byte as in the existing files.
- **No comments.** Names, types and tests carry the intent.
- **KDoc on public API only**, with `@param`, `@return`, `@throws` and `@since`, stating behaviour on invalid input,
  limits, thread safety and security considerations.
- **No `else`**, at most two chained calls, at most two returns per function, one top-level type per file, no package
  for a single file.
- **No `!!`, no `lateinit`, explicit API, no public `data class`**; public values are immutable, public collections are
  copied with `immutableList`, and values write `equals`, `hashCode` and `toString` by hand.
- **No `Regex`.** Names, revisions, URLs and keys are checked and the output of git is read by hand-written scanners.
- **No library prefix.** `Repository`, `Branch`, `RefName`; never `KommitRepository`.
- **Nothing global**: no singletons with state, no threads or timers of kommit's own. Git runs in the scope and on the
  dispatcher of the launcher the application hands to `git`.
- **Logging through kore-kheck only.** A `Git` logs to the `Logger` of `kore-kheck` set in `GitBuilder.logging { }`,
  a `GitLogging` that defaults to `None`.
  - `kore-kheck` is the one logging dependency of kommit. kommit never depends on `kheck-core` or `kheck-testing`,
    not even in tests; tests use the `RecordingLogger` fixture.
  - `GitLog` in `internal/log` is the only caller of the logger. It makes its child logger `git` once per `Git`.
  - Every call goes through the inline `log` of `kore-kheck`, so a disabled level never builds a record, and runs
    inside `LogWriter.write`, which contains every failure of the logger.
  - Messages are constant sentences and never interpolated. Field keys come from `LogKeys.kt` and start with
    `kommit.git.`, except `error.type` of OpenTelemetry. A record carries the git subcommand, which is always a
    constant of kommit, exit codes, durations, versions, counts and the kind of a failure; never arguments, paths,
    URLs, the authorization, messages, the environment or what git writes.
  - A failure of the machine or of git itself is logged at Warn, a failure an application expects at Debug.
  - A new observation gets its log record and a test of its level, logger and fields; `LoggingCostTest` keeps the
    disabled path free of allocations.
- **Metrics through kollect only.** `GitBuilder.metrics { }` hands a `MeterRegistry`; `GitMeters` in `internal/log` is
  its only caller and declares its families once per `Git`. Names start with `kommit.git.`, labels are constants of
  kommit under the same rule as log fields, every call runs inside `isolated`, and `MetricsCostTest` keeps the path
  without a registry free of allocations.

## Git rules

- **Git is untrusted output.** Every reader returns `null` for output it cannot read, which becomes
  `GitFailure.Unreadable`; it never guesses. The output of a call is bounded by `GitBuilder.outputLimit`; a streamed
  call (`RepositoryCalls.stream`, `GitRunner.stream`) is bounded by `GitLimits.MAX_RECORD_LENGTH` per record and ends
  git when its collector stops. Paths are read from NUL-separated or porcelain output, never from quoted headers.
- **Conflicts are results.** An operation that joins histories returns a `MergeResult`; a conflict is
  `MergeResult.Conflicted` with its paths, read through `Joining`, never a `GitFailure`.
- **Callbacks of the application are foreign code.** A progress callback runs inside `isolated`, is logged once per
  command at Warn when it throws, and never changes the outcome.
- **No input is an option.** `RefName`, `RemoteName`, `Revision`, `RemoteUrl` and `ConfigKey` never start with `-`;
  they and paths are passed after `--end-of-options` or `--` wherever git takes them. `RemoteUrl` refuses `ext::`
  and `fd::`. A message reaches git through its standard input, never as an argument.
- **Git runs hardened.** `gitEnvironment` removes the variables that redirect git to another repository, index,
  configuration or program, sets `LC_ALL=C`, `GIT_TERMINAL_PROMPT=0`, `GIT_OPTIONAL_LOCKS=0` and
  `GIT_LITERAL_PATHSPECS=1`, forbids the `ext` transport and turns off `core.fsmonitor`. The authorization reaches git
  through `GIT_CONFIG_*` variables, never through its arguments. Git never waits for a person: the editors are `:`,
  the pager is `cat` and `SSH_ASKPASS` refuses. `GitBuilder.hooks`, `signing` and `transports` become configuration
  there as well; the file transport stays `user`, so submodules never clone local paths. A new setting goes into
  `GitEnvironment` and the builder.
- **Failures are values.** An operation returns an `Outcome` of Kore; a failure of git is a `GitFailure`, told apart by
  what git writes under `LC_ALL=C`. An argument that breaks a limit is a mistake of the caller and throws before git
  starts.
- **No input in messages.** Paths, names and messages are shown through `SafeText`; a URL, the detail of a failure and
  the authorization are never shown in a `toString`.
- **Limits before work.** `GitLimits` bounds names, revisions, URLs, keys, paths, messages and counts. A new limit goes
  there.

## Tests

- Kotest `FunSpec` only, Kotest assertions only, no mocking library; fakes come from `knot-testing`, such as its
  `ScriptedLauncher`, from `kommit-testing` or a `fixture`.
- Tests live in `src/commonUnitTest/kotlin`, which runs on every target, in the package of the code they test; a test
  that needs the JVM lives in `src/jvmUnitTest/kotlin`. The tests against the installed git live in
  `src/jvmIntegrationTest/kotlin` and build their repositories with `TestGit` and `fixture { }`. `src/test` is
  rejected by the build. A `fixture` folder holds at least two files.
- Every reader is tested with output it reads and output it refuses; injection tests with the hostile fragments of
  `kore-testing` for everything that shows input.

## Build

- Every module applies exactly one plugin, `kommit.host-library` or `kommit.bom`, and declares nothing but its
  description and its dependencies, through the configurations of the source sets such as `commonMainApi`.
- Dependencies are declared in `gradle/libs.versions.toml`. JetBrains libraries and the Davils libraries Kore, Knot,
  kollect and konfetti may be added when needed, and `kore-kheck` is the one logging dependency; every other
  dependency needs the approval of a maintainer. The comments of the catalog say what each entry is for, and an entry
  read only through `findVersion` or `findLibrary` carries `#noinspection UnusedVersionCatalogEntry`.
- After a dependency changes, refresh the locks and the verification metadata and review what changed:

  ```bash
  ./gradlew kreateResolveAndLockAll :build-logic:dependencies --write-locks --write-verification-metadata pgp,sha256 --export-keys --no-configuration-cache
  ```

- Only `repo.davils.com` serves `com.davils` and its subgroups, through `exclusiveContent`. Nothing is ever resolved
  from `mavenLocal()`; a local build installed by `kreateLocalPublish` comes only through the repository the Kreate
  settings plugin declares, and only while local mode is on. `gradle/verification-metadata.xml` trusts `com.davils`
  artifacts only by the signature of the Davils release key; the one exception is the exact trust rule of Kreate for
  `-local-SNAPSHOT` builds, which the pipeline removes before every CI build.
- An `ignore` rule of the assurance gate has a reason, the exact module and an expiry no more than six months ahead.

## Kore internals

kommit opts into these `@DavilsInternal` declarations of Kore: `SafeText.quoted`, `SafeText.REDACTED`,
`immutableList` and `immutableSet`. A new use is added here and to the table of Kore's `AGENTS.md`.

## Public API

The `api/*.api` dumps are the contract. A deliberate change is recorded with `./gradlew kreateApiDump` and gets a
`CHANGELOG.md` entry. A breaking change needs a major version and a commit marked as breaking.

## Releases

The version lives in `gradle.properties`. Every build without a release tag is a `-SNAPSHOT`; a release is a tag
without a `v` on a commit of `main`, published to `https://repo.davils.com`, never to Maven Central. A release of
kommit needs released versions of Kreate, Kore and Knot.

## Git

Work on `develop`, release from `main`. Conventional Commits in English with the module as scope. Small commits, one
concern each. Commit only when asked. No `Co-Authored-By` trailer and no other attribution to tools or AI assistants.
