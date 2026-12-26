# Architecture

`virtual-thread-pinning-detector` is a small JDK-only library in the package `io.github.trysac.virtual_thread_pinning_detector`.

## Public API

- `PinningDetector`: `run(Runnable)`, `assertNoPinning(Runnable)` and `withThreshold(Duration)`, which returns a `PinningDetector.Configured` with the same two instance methods and a `threshold()` accessor.
- `PinningReport`: the events of a run, longest first, capped at `MAX_EVENTS` (10000); `hasPinning()` and `longest()`.
- `PinningEvent`: `duration()`, `stackTrace()` and `culprit()`.
- `PinningDetectorException`: the single base error for failures of the detector itself, with a stable `code()`.

## Flow of a run

1. A Flight Recorder `Recording` is created with `jdk.VirtualThreadPinned` enabled, the threshold set and stack traces on.
2. The action runs on a new virtual thread named `pinning-detector`; the caller joins it.
3. The recording is stopped. If the action threw, the throwable is rethrown unchanged (unchecked and `Error` as is; checked ones wrapped in `PinningDetectorException` with code `PINNING_ACTION_FAILED`). The recording is always closed.
4. Otherwise the recording is dumped to a temporary file, read with `RecordingFile`, filtered to the events of that virtual thread and of at least the threshold, and the temporary file is deleted.

## Internals

- `JfrPinningSource` is the only class that touches `jdk.jfr.consumer`; it converts recorded events into `PinningEvent` values (at most 256 frames each).
- `PinningReport` and `PinningEvent` are plain values, so the report logic is tested with built events on every JDK. The Flight Recorder reader is tested with custom events that run on every JDK.
- The culprit is the first frame whose class is not in `java.`, `jdk.` or `sun.`, formatted as `Class.method(File.java:line)` with the fully qualified class name.

## Limits

- Threshold: positive, at most one day.
- Report: at most 10000 events, the longest are kept.
- Stack: at most 256 frames per event.
