# kommit

kommit is the git library of Davils for Kotlin Multiplatform on the JVM and Kotlin/Native. It opens, creates and
clones repositories and reads and changes them with typed values and typed results: status, history and blame, patches
and file contents, branches, tags, remotes, fetch, pull and push with progress, merge, rebase, cherry-pick and revert
with their conflicts, reset, restore and clean, the stash, submodules, worktrees and the configuration of a repository.
It runs the git installed on the machine through the
`ProcessLauncher` of [Knot](https://github.com/davils-com/knot), without a shell and bounded in time and output, so it
behaves exactly like the git of the user: their configuration, credential helpers, SSH agent and hooks apply. It is
built on [Kore](https://github.com/davils-com/kore), logs through `kore-kheck` and is published under the
[Apache License 2.0](LICENSE).

| Module | Artifact | What it holds |
|---|---|---|
| `kommit-core` | `com.davils:kommit-core` | `git { }`, `Git`, `Repository`, branches, tags, remotes, configuration, values and failures |
| `kommit-testing` | `com.davils:kommit-testing` | Test support: `TestGit` and `fixture { }`, real temporary repositories |
| `kommit-bom` | `com.davils:kommit-bom` | One version for every module |

Every module targets `jvm`, `linuxX64`, `macosArm64` and `mingwX64`, as `knot-process` does. There is no WebAssembly
target, because a browser or a web worker cannot start processes. kommit requires Kotlin 2.4 or newer, on the JVM
JDK 25, and git 2.38.0 or newer on the machine.

## Installation

kommit is published to the Davils repository, not to Maven Central:

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        exclusiveContent {
            forRepository { maven("https://repo.davils.com/releases") }
            filter { includeGroupAndSubgroups("com.davils") }
        }
        mavenCentral()
    }
}
```

```kotlin
// build.gradle.kts
dependencies {
    implementation(platform("com.davils:kommit-bom:1.0.1"))
    implementation("com.davils:kommit-core")
    testImplementation("com.davils:kommit-testing")
}
```

A Maven build imports the same BOM, which manages the JVM artifact of every module:

```xml
<!-- pom.xml -->
<repositories>
    <repository>
        <id>davils</id>
        <url>https://repo.davils.com/releases</url>
    </repository>
</repositories>

<dependencyManagement>
    <dependencies>
        <dependency>
            <groupId>com.davils</groupId>
            <artifactId>kommit-bom</artifactId>
            <version>1.0.1</version>
            <type>pom</type>
            <scope>import</scope>
        </dependency>
    </dependencies>
</dependencyManagement>

<dependencies>
    <dependency>
        <groupId>com.davils</groupId>
        <artifactId>kommit-core-jvm</artifactId>
    </dependency>
</dependencies>
```

## Usage

```kotlin
val launcher = processLauncher(applicationScope, Dispatchers.IO) { name = "git" }
val git = git(launcher)

val repository = git.open("/srv/project").getOrElse { failure -> return report(failure) }

val status = repository.status()                              // Outcome<Status, GitFailure>
repository.add(listOf("README.md"))
repository.commit("Describe the project", author = Signature("Ada Lovelace", "ada@example.com"))

repository.branches.checkout(RefName("feature/search"), isCreating = true)
repository.tags.create(RefName("v1.1.0"), message = "Release 1.1.0")

repository.remotes.fetch(RemoteName("origin"), isPruning = true)
when (val pushed = repository.remotes.push(RemoteName("origin"), RefName("main"))) {
    is Outcome.Success -> pushed.value.updates                // one RefUpdate per ref of the remote
    is Outcome.Failure -> report(pushed.failure)              // such as GitFailure.Rejected with its refs
}
```

Every operation returns an `Outcome` of Kore that holds its result or a `GitFailure`: `NotARepository`,
`UnknownRevision`, `AlreadyExists`, `Conflict`, `NothingToCommit`, `NoOperationInProgress`, `Rejected`,
`AuthenticationFailed`, `TimedOut`, `OutputExceeded`, `NotStarted` when git is missing, `UnsupportedVersion`,
`Unreadable` or `Failed`. Expected failures are never thrown; an argument that breaks a limit of `GitLimits` throws
before git starts.

### Merges and conflicts

A merge, a pull, a rebase, a cherry-pick, a revert and applying a stash entry return a `MergeResult`. A conflict is a
result, not a failure: the repository stays in the operation until it is resolved or aborted.

```kotlin
when (val merged = repository.merge(Revision("feature"), mode = MergeMode.NoFastForward).getOrElse { return }) {
    MergeResult.UpToDate -> Unit
    is MergeResult.FastForwarded, is MergeResult.Merged -> deploy()
    is MergeResult.Conflicted -> {
        resolve(merged.paths)                                 // write the files, then stage them
        repository.add(merged.paths)
        repository.operations.resume()                        // or abort() to go back, skip() to drop a commit
    }
    MergeResult.Applied -> Unit
}
val operation = repository.operations.current()               // Merging, Rebasing, CherryPicking, Reverting, …
```

### History, patches and contents

```kotlin
val page = repository.history.log {
    range(from = Revision("v1.0.0"), to = Revision("HEAD"))
    maxCount = 50
    skip = 100
    author = "Ada"
    paths = listOf("src")
}
repository.history.stream { maxCount = 100_000 }.collect { commit -> index(commit) }   // Flow, ends git early
val base = repository.history.mergeBase(Revision("main"), Revision("feature"))
val distance = repository.history.count(Revision("main"), Revision("origin/main"))       // ahead and behind
val lines = repository.history.blame("README.md", lines = 1..20)

val patch = repository.patch {
    from = Revision("v1.0.0")
    contextLines = 1
    whitespace = Whitespace.IgnoreChange
}
patch.getOrNull()?.files?.forEach { file -> show(file.path, file.kind, file.hunks) }
val text = repository.contents.readText(Revision("HEAD"), "README.md")
```

### Transfers with progress

```kotlin
val clone = git.clone(RemoteUrl("https://github.com/davils-com/kommit.git"), "/tmp/kommit") {
    depth = 1
    filter = CloneFilter.Blobless
    onProgress = { progress -> bar.update(progress.phase, progress.done, progress.total) }
}
repository.remotes.pull(strategy = PullStrategy.Rebase) { progress -> log(progress) }
```

A callback runs on the coroutine that reads the output of git and must return quickly; one that throws is contained
and logged once at Warn, and the transfer goes on.

### Stash, submodules and worktrees

```kotlin
val entry = repository.stashes.push(message = "work in progress", isIncludingUntracked = true)
repository.stashes.pop()                                      // MergeResult; a conflict keeps the entry

repository.submodules.update(isRecursive = true)
val modules = repository.submodules.list()                    // path, commit and SubmoduleState

repository.worktrees.add("/srv/project-hotfix", branch = RefName("hotfix"), isCreatingBranch = true)
val trees = repository.worktrees.list()
```

### Configuration

```kotlin
val git = git(launcher) {
    executable = "/usr/bin/git"          // a bare name is looked up on the PATH of the environment
    environment = Environment.SYSTEM     // what git starts from; kommit hardens it, see below
    timeout = 30.seconds                 // local operations
    networkTimeout = 5.minutes           // clone, fetch, pull and push
    outputLimit = 16 * 1024 * 1024       // bytes git may write per operation
    authorization = "Bearer $token"      // optional header for remotes over HTTP
    hooks = Hooks.Disabled               // Enabled by default, as git does
    signing = Signing.Disabled           // User by default: the signing configuration of the user applies
    transports = setOf(Transport.Https, Transport.Ssh)  // every transport but ext by default
    logging { logger = engine.logger("app") }  // records through kore-kheck; Logger.None by default
    metrics { registry = meters }        // kollect timers and counters; none by default
}
```

### Metrics

With `metrics { }` a git records into a `MeterRegistry` of [kollect](https://github.com/davils-com/kollect): the timer
`kommit.git.command.duration` with the labels `command` and `outcome`, and the counter `kommit.git.command.failures`
with the labels `command` and `kind`. As in the logs, a label is a constant of kommit, never an argument, a path, a URL
or what git writes. Several gits may share one registry.

### Logging

kommit logs through the `Logger` of `kore-kheck`, which [kheck](https://github.com/davils-com/kheck) implements, and
writes nothing until `logging { }` names a logger. Its child `git` records the check of the installed version (Info,
or Error when git cannot be used), every command that completes (Debug) and every command that fails: at Warn when
git times out, floods, cannot start, cannot be read, refuses the credentials or fails unexpectedly, and at Debug for
the failures an application expects, such as `NotARepository` or `Rejected`. A record names the git subcommand, its
exit code, how long it took and the kind of a failure as `error.type`. It never carries arguments, paths, URLs, the
authorization, messages or what git writes. A logger that throws never changes an outcome.

Git never asks for a password: credentials come from the credential helpers and the SSH agent of the user, or from
`authorization`, which reaches git through its environment and never through its arguments.

## Testing

```kotlin
val git = TestGit.create(testScope, Dispatchers.IO)          // ignores the global and system configuration of git
val repository = git.fixture(temporaryDirectory) {
    file("README.md", "hello")
    commit("first")
    branch("feature")
    tag("v1.0.0")
    annotatedTag("v1.1.0", message = "Release")
    conflict("README.md", ours = "mine", theirs = "yours")  // leaves a real merge conflict
}
```

`FixtureBuilder` also checks out and merges branches, adds remotes and stashes changes.

Code that should not start git at all can take the `ScriptedLauncher` of `knot-testing`, which answers commands with
scripted results.

## Security

kommit treats the output of git and every repository it opens as untrusted. Names, revisions, URLs and configuration
keys are value types that never start with `-`, paths go after `--` and are literal, and messages go through the
standard input, so no input becomes an option. Git runs without a shell and without the variables that would redirect
it to another repository, index, configuration or program; the `ext` transport is forbidden and `core.fsmonitor`,
which a repository could use to run a program, is turned off. No `toString` shows a URL, the detail of a failure or
the authorization. Git never waits for a person: no editor, no pager, no password prompt and no SSH passphrase dialog.
Transports are allowed one by one, and the file transport is open to a user command only, so a submodule never
clones a local path. [SECURITY.md](SECURITY.md) describes the scope, the known limitations and how to report a
vulnerability.

## Non-goals

kommit runs git for an application, never for a person at a terminal. It does not offer an interactive rebase,
the patch mode of `add -p`, Git LFS, the verification of signatures, bisecting as an operation (a bisect in progress
is only reported), or credential helpers of its own; credentials come from the helpers and the SSH agent of the user
or from `authorization`.

## Building

```bash
./gradlew check
```

It needs JDK 25, git and network access: besides compilation with warnings as errors, Detekt over main and test
sources, the unit tests, the integration tests against the installed git and coverage, it runs Trivy, the standards
audit and the Kreate assurance gate. [AGENTS.md](AGENTS.md) holds the rules every change follows and
[CONTRIBUTING.md](CONTRIBUTING.md) how a change gets in.

## License

Copyright 2026 Davils. Licensed under the [Apache License, Version 2.0](LICENSE).
