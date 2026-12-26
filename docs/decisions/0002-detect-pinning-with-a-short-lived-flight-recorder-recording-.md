# Detect pinning with a short-lived Flight Recorder recording around a virtual thread

Status: accepted (generated, pending human review)

## Context

Virtual threads that block while holding a monitor or in a native call pin their carrier thread. The JDK reports this only as the jdk.VirtualThreadPinned Flight Recorder event. A test library has to turn that event into a pass/fail result with a stack frame to fix, without agents or bytecode changes, and without third-party dependencies.

## Decision

PinningDetector starts an in-process jdk.jfr.Recording with only jdk.VirtualThreadPinned enabled, runs the action on a dedicated virtual thread, stops the recording, dumps it to a temporary file and reads it with RecordingFile. Only events of that virtual thread and at least the threshold are kept. The reader is isolated in the package-private JfrPinningSource, and PinningEvent and PinningReport are plain values built from StackTraceElement, so the report logic is testable on every JDK. Static run and assertNoPinning use the default 20 ms threshold, and withThreshold returns a Configured detector with the same methods. The action type is Runnable, and an action exception is rethrown unchanged. Detector failures use one PinningDetectorException with stable codes.

## Consequences

The library needs no dependency beyond the JDK and works in any test framework. The recording is scoped to one call and always closed. Each run costs one recording and a temporary file. The culprit file name is derived from the class name because JFR frames carry none. JFR stack depth limits apply. From JDK 24 synchronized no longer pins, so tests that need it are skipped there. The action cannot throw checked exceptions, and it must not rely on the calling thread.
