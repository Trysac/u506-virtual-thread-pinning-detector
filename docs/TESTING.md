# Testing

## Running

```sh
mvn test                  # JUnit 5 and jqwik tests, with a JaCoCo report in target/site/jacoco/
java scripts/Check.java   # every gate, as CI and the factory run it
```

## Policy

- Line coverage of the library (measured by JaCoCo) must stay at or above 80 %; the gate fails below it.
- Tests exercise the public API and assert returned values, thrown exceptions (`assertThrows`) and their messages.
- Property tests (jqwik `@Property`) check the report and culprit logic against simple oracles.
- Tests that need pinning from `synchronized` are skipped with `assumeTrue` when `Runtime.version().feature()` is 24 or higher.
- Tests are deterministic: no network and no remote service.

## Existing tests

All tests are in `src/test/java/io/github/trysac/virtual_thread_pinning_detector/`:

- `PinningDetectorTest`: runs the detector against the real Flight Recorder. Covers a clean action, a `synchronized` sleep that pins (skipped from JDK 24), the culprit in `assertNoPinning` messages, a long threshold, invalid thresholds, a `null` action, exception passthrough with the recording closed, `Error` passthrough, execution on a virtual thread, `rethrow` for unchecked and checked throwables, `check` on the longest event, interrupt handling in `await`, and tolerant deletion in `deleteQuietly`.
- `PinningEventTest`: culprit selection outside the JDK packages, names that only look like JDK packages, the unknown culprit, frame formatting, argument validation, defensive copying and equality.
- `PinningReportTest`: longest-first ordering, the empty report, filtering by threshold, the `MAX_EVENTS` cap, argument validation and immutability, and equality.
- `PinningPropertiesTest`: jqwik properties comparing the report with a sorted filter oracle and the culprit with the first application frame.
- `JfrPinningSourceTest`: reads custom events that run on every JDK, checks that only the requested event and thread are returned, that an unreadable file gives `PINNING_RECORDING_FAILED`, and the file-name derivation from class names.
- `PinningDetectorExceptionTest`: stable codes, causes and the action-failed message.

## Layout

Tests live in `src/test/java/` in the library's package, one `*Test.java` class per area. Fixtures and golden files go in `src/test/resources/fixtures/`.
