# AGENTS.md

Binding rules for every agent and every person working in this repository. kommit is the git library of Davils: typed
Kotlin access to repositories, status, history, diffs, branches, tags, remotes, fetch, pull, push, configuration and
the stash, over the git installed on the machine, for Kotlin on the JVM, built on [Kore](https://github.com/davils-com/kore)
and [Knot](https://github.com/davils-com/knot). It is published under the Apache License 2.0 and is built to the
standard it is used for, with security first.

## Repository

| Module | Artifact | Purpose |
|---|---|---|
| `kommit-core` | `com.davils:kommit-core` | `git { }`, `Git`, `Repository` and its branches, tags, remotes and configuration, the value types, the results and failures, and the hand-written readers of the output of git |
| `kommit-testing` | `com.davils:kommit-testing` | Test support: `TestGit`, a git apart from the configuration of the user, and `fixture { }`, real temporary repositories with files, commits, branches and tags; never on a production class path |
| `kommit-bom` | `com.davils:kommit-bom` | The bill of materials |
| `build-logic` | - | One convention plugin per Kreate concern; they hold nothing but `plugins { }` and `kreate { }` |

The root package of a module is `com.davils.kommit.<module without kommit->`, such as `com.davils.kommit.core`, and its
Java module, named as `Automatic-Module-Name`, has the same name. kommit is new code, not a port. It runs git through
the `ProcessLauncher` of `knot-process`, which starts it without a shell, bounds its time and its output and ends its
whole process tree; kommit starts no process itself. The command lines, the environment and the readers of the output
live in the `internal` package of `kommit-core`; nothing outside the module reaches them.

## Targets

Every module is a JVM library, as `knot-process` is. Git must be installed, at least version 2.38.0
(`GitVersion.MINIMUM`); the first operation of a `Git` checks it once.

## Verify

```bash
./gradlew check
```

Nothing is done until it is green: compilation with warnings as errors, Detekt with the Kreate rule set and
`allRules` over main and test sources, the unit tests, the integration tests against the installed git, Kover at 97 %
of lines, branches and instructions, the API and semver check, the license header and changelog checks, every Trivy
scan, the standards audit and the assurance gate. `check` needs the network and git. The build runs on JDK 25.

While `knot-process` is not released, kommit builds against a local build of Knot: `./gradlew kreateLocalPublish
-Pkreate.local=false` in Knot, then every build here with `-Pkreate.local=true -Pkreate.local.only=knot`. Locks of
configurations that resolve the local build are written once Knot is released.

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

## Git rules

- **Git is untrusted output.** Every reader returns `null` for output it cannot read, which becomes
  `GitFailure.Unreadable`; it never guesses. The output of a call is bounded by `GitBuilder.outputLimit`.
- **No input is an option.** `RefName`, `RemoteName`, `Revision`, `RemoteUrl` and `ConfigKey` never start with `-`;
  they and paths are passed after `--end-of-options` or `--` wherever git takes them. `RemoteUrl` refuses `ext::`
  and `fd::`. A message reaches git through its standard input, never as an argument.
- **Git runs hardened.** `gitEnvironment` removes the variables that redirect git to another repository, index,
  configuration or program, sets `LC_ALL=C`, `GIT_TERMINAL_PROMPT=0`, `GIT_OPTIONAL_LOCKS=0` and
  `GIT_LITERAL_PATHSPECS=1`, forbids the `ext` transport and turns off `core.fsmonitor`. The authorization reaches git
  through `GIT_CONFIG_*` variables, never through its arguments. A new setting goes there.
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
- Tests live in `src/unitTest/kotlin` in the package of the code they test; the tests against the installed git live
  in `src/integrationTest/kotlin` and build their repositories with `TestGit` and `fixture { }`. A `fixture` folder
  holds at least two files.
- Every reader is tested with output it reads and output it refuses; injection tests with the hostile fragments of
  `kore-testing` for everything that shows input.

## Build

- Every module applies exactly one plugin, `kommit.jvm-library` or `kommit.bom`, and declares nothing but its
  description and its dependencies.
- Dependencies are declared in `gradle/libs.versions.toml`. JetBrains libraries and the Davils libraries Kore, Knot,
  kollect and konfetti may be added when needed; every other dependency needs the approval of a maintainer.
- After a dependency changes, refresh the locks and the verification metadata and review what changed:

  ```bash
  ./gradlew kreateResolveAndLockAll :build-logic:dependencies --write-locks --write-verification-metadata pgp,sha256 --export-keys --no-configuration-cache
  ```

- An `ignore` rule of the assurance gate has a reason, the exact module and an expiry no more than six months ahead.

## Kore internals

kommit opts into these `@DavilsInternal` declarations of Kore: `SafeText.quoted`, `SafeText.REDACTED` and
`immutableList`. A new use is added here and to the table of Kore's `AGENTS.md`.

## Public API

The `api/*.api` dumps are the contract. A deliberate change is recorded with `./gradlew kreateApiDump` and gets a
`CHANGELOG.md` entry. A breaking change needs a major version and a commit marked as breaking.

## Releases

The version lives in `gradle.properties`. Every build without a release tag is a `-SNAPSHOT`; a release is a tag
without a `v` on a commit of `main`, published to `https://repo.davils.com`, never to Maven Central. A release of
kommit needs a released `knot-process`.

## Git

Work on `develop`, release from `main`. Conventional Commits in English with the module as scope. Small commits, one
concern each. Commit only when asked. No `Co-Authored-By` trailer and no other attribution to tools or AI assistants.
