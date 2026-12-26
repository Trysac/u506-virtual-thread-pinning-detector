# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project
adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- Add PinningDetector, PinningReport and PinningEvent: run test code on a virtual thread, record jdk.VirtualThreadPinned with Flight Recorder and report or assert the culprit frame.
- Initial project structure from the factory utility template.
