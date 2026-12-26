# Project record

## Objective

Detect pinned virtual threads in Java 21 tests and report the code block that held the carrier thread, using Flight Recorder events. A virtual thread that blocks inside a `synchronized` block or a native call pins its carrier thread; the library runs test code on a virtual thread, records `jdk.VirtualThreadPinned` and reports the stack frame to fix.

## Scope

- In scope: the public API `PinningDetector`, `PinningReport` and `PinningEvent`, documented in [README.md](../README.md) and tested.
- Out of scope: production monitoring, agents, bytecode changes, test-framework extensions, and anything that needs dependencies or I/O without an accepted ADR.

## Timeline

| Date | Event                                                 |
| ---- | ----------------------------------------------------- |
| 2026 | Repository created from the factory utility template. |

## Effort metrics

Measured values only; a value that has not been measured stays "pending measurement".

| Metric                  | Value               |
| ----------------------- | ------------------- |
| Tokens (input / output) | 45508 / 82040       |
| Hours (human)           | pending measurement |
| Cost (USD)              | 0.4428              |
