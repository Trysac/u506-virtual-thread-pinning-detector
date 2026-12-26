package io.github.trysac.virtual_thread_pinning_detector;

import java.time.Duration;
import java.util.List;
import java.util.Objects;

/** One period during which a virtual thread held its carrier thread. */
public final class PinningEvent {

  /** Culprit reported when no stack frame lies outside the JDK packages. */
  public static final String UNKNOWN_CULPRIT = "<unknown>";

  private final Duration duration;
  private final List<StackTraceElement> stackTrace;

  /**
   * Creates an event.
   *
   * @param duration how long the carrier thread was held, never negative
   * @param stackTrace the frames of the pinned virtual thread, innermost first
   * @throws NullPointerException when an argument is null
   * @throws IllegalArgumentException when the duration is negative
   */
  public PinningEvent(Duration duration, List<StackTraceElement> stackTrace) {
    Objects.requireNonNull(duration, "duration");
    Objects.requireNonNull(stackTrace, "stackTrace");
    if (duration.isNegative()) {
      throw new IllegalArgumentException("duration must not be negative");
    }
    this.duration = duration;
    this.stackTrace = List.copyOf(stackTrace);
  }

  /**
   * Returns how long the carrier thread was held.
   *
   * @return the duration
   */
  public Duration duration() {
    return duration;
  }

  /**
   * Returns the frames of the pinned virtual thread, innermost first.
   *
   * @return an unmodifiable list of frames
   */
  public List<StackTraceElement> stackTrace() {
    return stackTrace;
  }

  /**
   * Returns the first frame outside the packages java., jdk. and sun., as
   * Class.method(File.java:line).
   *
   * @return the frame to fix, or {@link #UNKNOWN_CULPRIT} when every frame is in the JDK
   */
  public String culprit() {
    for (StackTraceElement frame : stackTrace) {
      if (!isJdkFrame(frame)) {
        return formatFrame(frame);
      }
    }
    return UNKNOWN_CULPRIT;
  }

  private static boolean isJdkFrame(StackTraceElement frame) {
    String name = frame.getClassName();
    return name.startsWith("java.") || name.startsWith("jdk.") || name.startsWith("sun.");
  }

  static String formatFrame(StackTraceElement frame) {
    String file = frame.getFileName();
    String location;
    if (frame.isNativeMethod()) {
      location = "Native Method";
    } else if (file == null) {
      location = "Unknown Source";
    } else if (frame.getLineNumber() >= 0) {
      location = file + ":" + frame.getLineNumber();
    } else {
      location = file;
    }
    return frame.getClassName() + "." + frame.getMethodName() + "(" + location + ")";
  }

  @Override
  public boolean equals(Object other) {
    if (!(other instanceof PinningEvent that)) {
      return false;
    }
    return duration.equals(that.duration) && stackTrace.equals(that.stackTrace);
  }

  @Override
  public int hashCode() {
    return Objects.hash(duration, stackTrace);
  }

  @Override
  public String toString() {
    return "PinningEvent[duration=" + duration + ", culprit=" + culprit() + "]";
  }
}
