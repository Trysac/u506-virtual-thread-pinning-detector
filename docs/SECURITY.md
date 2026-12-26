# Security notes

## Threat model

`io.github.trysac:virtual-thread-pinning-detector` is a library that runs caller-supplied code on a virtual thread inside a Flight Recorder recording and reads the recorded pinning events. It performs no network access. Its local I/O is limited to one temporary `.jfr` file, created with `Files.createTempFile`, read, and deleted afterwards.

Defended:

- **Supply chain**: the library has no runtime dependencies and uses only the standard library (`jdk.jfr`). Build plugins and test dependencies are pinned to exact versions in `pom.xml`; OSV-Scanner runs over Maven's resolved artifacts and `pom.xml` in the gates; Dependabot runs weekly; CI actions are pinned by commit SHA with minimal workflow permissions.
- **Leaked secrets**: `gitleaks` runs in the local gates and in CI; `.env` files are git-ignored.
- **Insecure code**: Error Prone and javac `-Xlint:all` run with warnings as errors, together with the factory's Semgrep rules.
- **Invalid input**: a `null` action or `null` threshold throws `NullPointerException`; a non-positive or above-one-day threshold throws `IllegalArgumentException`.
- **Temporary file leakage**: the dump file is deleted in a `finally` block; a failed deletion is logged as a warning and not rethrown.
- **Resource leaks**: the Flight Recorder `Recording` is closed by try-with-resources, including when the action throws.

Not defended:

- The action runs with the caller's full privileges; the library does not sandbox it, and it can do anything the test code can do.
- The temporary dump file is created in the default temporary directory with the platform's default permissions; recorded frames may contain class and method names of the code under test.
- Recorded events are capped: at most 256 frames per event and 10000 events per report. Deeper stacks are truncated, so the culprit may be missing.
- The library does not verify the integrity of the JDK or of Flight Recorder data.
- Pinning detection is limited to the virtual thread started by the detector; other threads are not observed.

## Publishing

Releases are git tags; publishing to Maven Central needs a namespace account and a signing key, which are never stored in the repository.

To report a vulnerability, see [SECURITY.md](../SECURITY.md).
