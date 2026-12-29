# Security Policy

## Supported Versions

Security fixes are released for the latest minor version of the current major release.

| Version | Supported |
|---------|-----------|
| 1.0.x   | Yes       |

## Reporting a Vulnerability

**Do not open a public issue for a security problem.**

Report it privately through GitHub's
[private vulnerability reporting](https://github.com/davils-com/kommit/security/advisories/new),
or by email to development@davils.com.

Please include:

- the affected kommit version, module, operating system and JDK,
- a description of the impact — what an attacker gains,
- the steps to reproduce it, ideally as a minimal Kotlin snippet or test,
- any mitigation you are already aware of.

We acknowledge a report within three working days and agree on a disclosure date with you.

## Scope

kommit is a library: it runs git with the privileges of the application that uses it. It treats the output of git,
every repository it opens and every name, path, URL and message a caller hands it as untrusted.

The following are **in scope**:

- a name, a revision, a URL, a key, a path or a message that git reads as an option or that runs a command,
- a variable of the environment of the application that redirects git to another repository, index or program
  although kommit removes it,
- output of git or a repository that makes kommit use unbounded memory, hang, or crash with an unexpected exception,
- text from git or a repository that reaches a message or a `toString` unescaped,
- a URL, the detail of a failure or the authorization that appears in a `toString`,
- a value that passes validation although it breaks a documented limit.

The following are **not** vulnerabilities in kommit:

- a vulnerability in git, the JDK, the Kotlin standard library, `kotlinx.coroutines` or a Davils library kommit builds
  on — report those to the respective project,
- what the configuration of the user, a credential helper or a hook that the user installed does; kommit runs git as
  the user would,
- `kommit-testing` on a production class path; it is test support by design.

## Known Limitations

- Hooks of a repository run as they would for the user, as `GitBuilder.hooks` is `Hooks.Enabled` by default. Opening a
  repository that someone else controls runs its hooks on commit, checkout and merge; `Hooks.Disabled` points
  `core.hooksPath` at an empty location for every command of the git.
- Signing follows the configuration of the user by default. A key that needs a passphrase cannot be unlocked, as no
  program may ask for it; `Signing.Disabled` turns `commit.gpgsign`, `tag.gpgsign` and `rebase.gpgsign` off.
- SSH never asks: `SSH_ASKPASS` is a program that refuses and the terminal is never used. A host key that is not
  known or a key that needs a passphrase fails the command instead of waiting; host keys and keys come from the
  `known_hosts` and the SSH agent of the user.
- The transports are allowed through `protocol.<name>.allow` from `GitBuilder.transports`; `ext` is always refused.
  The file transport is allowed for commands of the application only, never for a submodule, as git protects against
  CVE-2022-39253; a submodule with a local path cannot be cloned or updated.
- kommit tells failures apart by the messages git writes with `LC_ALL=C`. A message that a future version of git
  changes ends as `GitFailure.Failed` instead of the specific failure.

## Verifying a Release

Releases are published to `https://repo.davils.com/releases` and signed with the release key of Davils; its
fingerprint is published in this section with the first release, so a consumer can pin it as a `trusted-key` in its
own `gradle/verification-metadata.xml`. A release also carries a signed build provenance attestation made by the
GitHub Actions run that built it:

```bash
gh attestation verify kommit-core-jvm-1.0.1.jar --repo davils-com/kommit --signer-repo davils-com/kotlin-workflow
```

Snapshots in `https://repo.davils.com/snapshots` are neither signed nor attested and are not meant for production.
