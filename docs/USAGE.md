# Usage

```java
PinningReport report = PinningDetector.run(() -> {});
System.out.println(report.hasPinning() + " " + report.events().size());
```

This prints `false 0`, because the action never blocks while pinned.

To fail a test on pinning, call `PinningDetector.assertNoPinning(action)`. To report only pinning of at least 50 ms, call `PinningDetector.withThreshold(Duration.ofMillis(50)).run(action)`.

The action is a `Runnable` and runs on a virtual thread, so code that depends on the calling thread must not be passed in. Exceptions of the action reach the caller unchanged.
