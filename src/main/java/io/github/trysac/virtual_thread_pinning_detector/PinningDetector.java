package io.github.trysac.virtual_thread_pinning_detector;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import jdk.jfr.Recording;

/** Runs test code on a virtual thread and reports where it pinned the carrier thread. */
public final class PinningDetector {

  /** The shortest pinning that is reported unless another threshold is chosen: 20 ms. */
  public static final Duration DEFAULT_THRESHOLD = Duration.ofMillis(20);

  /** The longest threshold that can be configured: one day. */
  public static final Duration MAX_THRESHOLD = Duration.ofDays(1);

  private static final String MESSAGE_PREFIX = "Virtual thread pinned: ";
  private static final System.Logger LOG = System.getLogger(PinningDetector.class.getName());
  private static final Configured DEFAULT = new Configured(DEFAULT_THRESHOLD);

  private PinningDetector() {}

  /**
   * Runs the action on a virtual thread with the default threshold and reports its pinning.
   *
   * @param action the code to run; an exception it throws reaches the caller unchanged
   * @return the pinning events recorded while the action ran
   * @throws NullPointerException when {@code action} is null
   * @throws PinningDetectorException when the recording cannot be created or read
   */
  public static PinningReport run(Runnable action) {
    return DEFAULT.run(action);
  }

  /**
   * Runs the action like {@link #run(Runnable)} and fails when it pinned its carrier thread.
   *
   * @param action the code to run
   * @throws AssertionError when pinning was recorded, naming the culprit of the longest event
   * @throws NullPointerException when {@code action} is null
   */
  public static void assertNoPinning(Runnable action) {
    DEFAULT.assertNoPinning(action);
  }

  /**
   * Returns a detector that ignores pinning events shorter than the threshold.
   *
   * @param threshold the shortest pinning to report, positive and at most one day
   * @return the configured detector
   * @throws NullPointerException when {@code threshold} is null
   * @throws IllegalArgumentException when the threshold is zero, negative or above one day
   */
  public static Configured withThreshold(Duration threshold) {
    Objects.requireNonNull(threshold, "threshold");
    if (threshold.isZero() || threshold.isNegative()) {
      throw new IllegalArgumentException("threshold must be positive");
    }
    if (threshold.compareTo(MAX_THRESHOLD) > 0) {
      throw new IllegalArgumentException("threshold must be at most one day");
    }
    return new Configured(threshold);
  }

  static void check(PinningReport report) {
    if (report.hasPinning()) {
      PinningEvent longest = report.events().get(0);
      throw new AssertionError(MESSAGE_PREFIX + longest.culprit());
    }
  }

  static void await(Thread thread) {
    try {
      thread.join();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw PinningDetectorException.interrupted(e);
    }
  }

  static void rethrow(Throwable thrown) {
    if (thrown instanceof RuntimeException runtime) {
      throw runtime;
    }
    if (thrown instanceof Error error) {
      throw error;
    }
    throw PinningDetectorException.actionFailed(thrown);
  }

  static void deleteQuietly(Path file) {
    if (file == null) {
      return;
    }
    try {
      Files.deleteIfExists(file);
    } catch (IOException e) {
      LOG.log(System.Logger.Level.WARNING, "could not delete the temporary recording", e);
    }
  }

  /** A detector with a fixed threshold, created by {@link PinningDetector#withThreshold}. */
  public static final class Configured {

    private final Duration threshold;

    private Configured(Duration threshold) {
      this.threshold = threshold;
    }

    /**
     * Returns the shortest pinning this detector reports.
     *
     * @return the threshold
     */
    public Duration threshold() {
      return threshold;
    }

    /**
     * Runs the action on a virtual thread and reports the pinning it caused.
     *
     * @param action the code to run; an exception it throws reaches the caller unchanged
     * @return the pinning events of at least the threshold, longest first
     * @throws NullPointerException when {@code action} is null
     * @throws PinningDetectorException when the recording cannot be created or read
     */
    public PinningReport run(Runnable action) {
      Objects.requireNonNull(action, "action");
      AtomicReference<Throwable> failure = new AtomicReference<>();
      try (Recording recording = new Recording()) {
        recording.enable(JfrPinningSource.EVENT_NAME).withThreshold(threshold).withStackTrace();
        recording.start();
        Thread worker = newWorker(action, failure);
        long threadId = worker.threadId();
        worker.start();
        await(worker);
        recording.stop();
        Throwable thrown = failure.get();
        if (thrown != null) {
          rethrow(thrown);
        }
        return collect(recording, threadId);
      }
    }

    /**
     * Runs the action like {@link #run(Runnable)} and fails when it pinned its carrier thread.
     *
     * @param action the code to run
     * @throws AssertionError when pinning was recorded, naming the culprit of the longest event
     * @throws NullPointerException when {@code action} is null
     */
    public void assertNoPinning(Runnable action) {
      check(run(action));
    }

    private static Thread newWorker(Runnable action, AtomicReference<Throwable> failure) {
      Runnable body = () -> runAndCapture(action, failure);
      return Thread.ofVirtual().name("pinning-detector").unstarted(body);
    }

    private static void runAndCapture(Runnable action, AtomicReference<Throwable> failure) {
      try {
        action.run();
      } catch (Throwable thrown) {
        failure.set(thrown);
      }
    }

    private PinningReport collect(Recording recording, long threadId) {
      Path file = null;
      try {
        file = Files.createTempFile("virtual-thread-pinning-", ".jfr");
        recording.dump(file);
        return PinningReport.filtered(JfrPinningSource.readEvents(file, threadId), threshold);
      } catch (IOException e) {
        throw PinningDetectorException.recordingFailed(e);
      } finally {
        deleteQuietly(file);
      }
    }
  }
}
