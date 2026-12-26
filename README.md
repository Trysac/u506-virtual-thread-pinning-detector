# virtual-thread-pinning-detector

Detects pinned virtual threads in Java 21 tests and reports the code block that held the carrier thread, using Flight Recorder events.

A virtual thread that blocks inside a `synchronized` block or a native call pins its carrier thread, and nothing in a normal test run shows it. This library runs a block of test code on a new virtual thread, records the JDK event `jdk.VirtualThreadPinned` with Flight Recorder and reports the events, or fails the test with the stack frame to fix. It uses only the JDK (`jdk.jfr`); there are no dependencies.

## Installation

The package is not published. Install it from the repository into your local Maven repository:

```
git clone https://github.com/Trysac/u506-virtual-thread-pinning-detector.git
cd u506-virtual-thread-pinning-detector
mvn -DskipTests install
```

Then add it to your project with test scope:

```xml
<dependency>
  <groupId>io.github.trysac</groupId>
  <artifactId>virtual-thread-pinning-detector</artifactId>
  <version>0.1.0</version>
  <scope>test</scope>
</dependency>
```

## Usage

Save this as `Demo.java`:

```java
import io.github.trysac.virtual_thread_pinning_detector.PinningDetector;
import io.github.trysac.virtual_thread_pinning_detector.PinningReport;

public class Demo {
  public static void main(String[] args) {
    PinningReport report = PinningDetector.run(() -> {});
    System.out.println(report.hasPinning() + " " + report.events().size());
  }
}
```

From the repository root, run `mvn -q -DskipTests package` and then `java -cp target/classes Demo.java`. It prints `false 0`.

## API summary

- `PinningDetector.run(Runnable)` returns a `PinningReport` with the events of at least the default threshold of 20 ms, longest first.
- `PinningDetector.assertNoPinning(Runnable)` throws `AssertionError` whose message is `Virtual thread pinned: ` followed by the culprit of the longest event, for example `com.acme.Slow.hold(Slow.java:12)`.
- `PinningDetector.withThreshold(Duration)` returns a `PinningDetector.Configured` that ignores shorter events. A zero or negative duration throws `IllegalArgumentException` with the message `threshold must be positive`; a duration above one day throws `IllegalArgumentException` with the message `threshold must be at most one day`.
- `PinningReport` holds at most 10000 events (`MAX_EVENTS`); the longest are kept. Methods: `events()`, `hasPinning()`, `longest()`.
- `PinningEvent` exposes `duration()`, `stackTrace()` (at most 256 frames, innermost first) and `culprit()`, the first frame outside the packages `java.`, `jdk.` and `sun.`. If none exists, `culprit()` returns `<unknown>`.
- An exception thrown by the action reaches the caller unchanged; a `null` action throws `NullPointerException`.
- Failures of the detector itself throw `PinningDetectorException`, whose `code()` is `PINNING_RECORDING_FAILED`, `PINNING_INTERRUPTED` or `PINNING_ACTION_FAILED`.

## Why not a test-framework extension

No alternative is named in the specification, so no comparison is made here. The library is a plain method call that works in any JUnit or other test runner.

## How to verify

```
mvn test
java scripts/Check.java
```

`mvn test` runs the unit and property tests. `java scripts/Check.java` runs every gate: format, lint, tests with coverage, documentation and secret scans.

## Limitations

- From JDK 24, `synchronized` no longer pins virtual threads, so the tests that need that pinning are skipped there with the reason `synchronized no longer pins from JDK 24`. Native calls can still pin.
- Only the virtual thread started by the detector is observed. Production monitoring, agents, bytecode changes and test-framework extensions are out of scope.
- JFR frames carry no file name, so `File.java` in the culprit is derived from the outermost class name.
- The stack is capped at 256 frames per event, so a deeper stack may hide the culprit.

See [docs/SECURITY.md](docs/SECURITY.md) for the threat model.

## License

MIT.
