# Third-Party Material

No published artifact of kommit contains third-party code.

kommit runs git, which the user installs; it neither bundles nor links it. The options, the output formats such as
`--porcelain=v2` and the messages of git that kommit reads follow the documentation of git. They are facts about a
program, not copied material. Git is a trademark of the Software Freedom Conservancy; kommit is not affiliated with or
endorsed by the Git project.

The build and the tests depend on libraries under their own licenses; `gradle/verification-metadata.xml` records
each of them, and the Trivy license scan of `./gradlew check` checks them.
