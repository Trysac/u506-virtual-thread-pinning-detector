package io.github.trysac.virtual_thread_pinning_detector;

/** Raised when the detector itself fails, as opposed to the code under test. */
public final class PinningDetectorException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  /** Code of a failure to create, dump or read the Flight Recorder data. */
  public static final String RECORDING_FAILED = "PINNING_RECORDING_FAILED";

  /** Code of a wait for the action that was interrupted. */
  public static final String INTERRUPTED = "PINNING_INTERRUPTED";

  /** Code of an action that failed with a checked throwable. */
  public static final String ACTION_FAILED = "PINNING_ACTION_FAILED";

  private final String code;

  /**
   * Creates the exception.
   *
   * @param code the stable machine-readable code
   * @param message a short message that never contains user input
   * @param cause the underlying cause
   */
  public PinningDetectorException(String code, String message, Throwable cause) {
    super(message, cause);
    this.code = code;
  }

  /**
   * Returns the stable machine-readable code of this failure.
   *
   * @return the code
   */
  public String code() {
    return code;
  }

  static PinningDetectorException recordingFailed(Throwable cause) {
    return new PinningDetectorException(RECORDING_FAILED, "could not use the recording", cause);
  }

  static PinningDetectorException interrupted(Throwable cause) {
    return new PinningDetectorException(INTERRUPTED, "interrupted while waiting", cause);
  }

  static PinningDetectorException actionFailed(Throwable cause) {
    return new PinningDetectorException(ACTION_FAILED, "the action failed", cause);
  }
}
