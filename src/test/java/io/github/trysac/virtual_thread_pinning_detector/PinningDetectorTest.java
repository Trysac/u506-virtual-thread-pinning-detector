package io.github.trysac.virtual_thread_pinning_detector;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import jdk.jfr.FlightRecorder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;

/** Tests of {@link PinningDetector} against the real Flight Recorder. */
class PinningDetectorTest {

  private static final String SKIP_REASON = "synchronized no longer pins from JDK 24";
  private static final String PREFIX = "Virtual thread pinned: ";
  private static final Object LOCK = new Object();

  private static void requireSynchronizedPinning() {
    assumeTrue(Runtime.version().feature() < 24, SKIP_REASON);
  }

  private static void sleepInsideSynchronized() {
    synchronized (LOCK) {
      try {
        Thread.sleep(50);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new IllegalStateException("interrupted", e);
      }
    }
  }

  private static boolean isCulpritOfThisTest(String culprit) {
    String cls = PinningDetectorTest.class.getName();
    return culprit.startsWith(cls + ".") && culprit.contains("(PinningDetectorTest.java:");
  }

  private static AssertionError failureOf(Runnable action) {
    return assertThrows(AssertionError.class, () -> PinningDetector.assertNoPinning(action));
  }

  private static String rejection(Duration threshold) {
    Executable call = () -> PinningDetector.withThreshold(threshold);
    return assertThrows(IllegalArgumentException.class, call).getMessage();
  }

  private static void throwIt(RuntimeException error) {
    throw error;
  }

  private static void awaitLatch(CountDownLatch latch) {
    try {
      latch.await();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  private static PinningEvent event(long millis, String className) {
    StackTraceElement jdk = new StackTraceElement("java.lang.Thread", "sleep", "Thread.java", 1);
    StackTraceElement app = new StackTraceElement(className, "hold", "Slow.java", 12);
    return new PinningEvent(Duration.ofMillis(millis), List.of(jdk, app));
  }

  @Test
  void cleanActionHasNoPinning() {
    PinningReport report = PinningDetector.run(() -> {});
    assertEquals(0, report.events().size());
    assertFalse(report.hasPinning());
  }

  @Test
  void sleepInsideSynchronizedPinsTheCarrier() {
    requireSynchronizedPinning();
    PinningReport report = PinningDetector.run(PinningDetectorTest::sleepInsideSynchronized);
    assertTrue(report.hasPinning());
    assertTrue(report.events().size() >= 1);
    PinningEvent longest = report.events().get(0);
    assertTrue(longest.duration().compareTo(Duration.ofMillis(20)) >= 0);
    assertTrue(isCulpritOfThisTest(longest.culprit()));
  }

  @Test
  void assertNoPinningNamesTheCulpritOfTheLongestEvent() {
    requireSynchronizedPinning();
    AssertionError error = failureOf(PinningDetectorTest::sleepInsideSynchronized);
    String message = error.getMessage();
    assertTrue(message.startsWith(PREFIX));
    assertTrue(isCulpritOfThisTest(message.substring(PREFIX.length())));
  }

  @Test
  void longThresholdIgnoresShorterEvents() {
    PinningDetector.Configured detector = PinningDetector.withThreshold(Duration.ofSeconds(5));
    PinningReport report = detector.run(PinningDetectorTest::sleepInsideSynchronized);
    assertEquals(0, report.events().size());
    assertFalse(report.hasPinning());
    assertEquals(Duration.ofSeconds(5), detector.threshold());
  }

  @Test
  void assertNoPinningAcceptsACleanAction() {
    assertDoesNotThrow(() -> PinningDetector.assertNoPinning(() -> {}));
  }

  @Test
  void rejectsInvalidThresholds() {
    assertEquals("threshold must be positive", rejection(Duration.ZERO));
    assertEquals("threshold must be positive", rejection(Duration.ofMillis(-5)));
    assertEquals("threshold must be at most one day", rejection(Duration.ofDays(2)));
    assertThrows(NullPointerException.class, () -> PinningDetector.withThreshold(null));
    PinningDetector.Configured day = PinningDetector.withThreshold(Duration.ofDays(1));
    assertEquals(Duration.ofDays(1), day.threshold());
  }

  @Test
  void rejectsANullAction() {
    assertThrows(NullPointerException.class, () -> PinningDetector.run(null));
  }

  @Test
  void exceptionOfTheActionReachesTheCallerAndTheRecordingIsClosed() {
    int before = FlightRecorder.getFlightRecorder().getRecordings().size();
    IllegalStateException boom = new IllegalStateException("boom");
    Runnable failing = () -> throwIt(boom);
    Executable call = () -> PinningDetector.run(failing);
    assertSame(boom, assertThrows(IllegalStateException.class, call));
    assertEquals(before, FlightRecorder.getFlightRecorder().getRecordings().size());
    assertEquals(0, PinningDetector.run(() -> {}).events().size());
  }

  @Test
  void errorOfTheActionReachesTheCallerUnchanged() {
    AssertionError broken = new AssertionError("broken");
    Runnable failing = () -> PinningDetector.rethrow(broken);
    Executable call = () -> PinningDetector.run(failing);
    assertSame(broken, assertThrows(AssertionError.class, call));
  }

  @Test
  void actionRunsOnAVirtualThread() {
    AtomicBoolean virtual = new AtomicBoolean();
    PinningDetector.run(() -> virtual.set(Thread.currentThread().isVirtual()));
    assertTrue(virtual.get());
  }

  @Test
  void rethrowKeepsUncheckedThrowablesAndWrapsCheckedOnes() {
    IllegalStateException unchecked = new IllegalStateException("x");
    assertSame(unchecked, assertThrows(IllegalStateException.class, () -> rethrowIt(unchecked)));
    IOException checked = new IOException("io");
    Executable call = () -> rethrowIt(checked);
    PinningDetectorException error = assertThrows(PinningDetectorException.class, call);
    assertEquals(PinningDetectorException.ACTION_FAILED, error.code());
    assertSame(checked, error.getCause());
  }

  private static void rethrowIt(Throwable thrown) {
    PinningDetector.rethrow(thrown);
  }

  @Test
  void checkNamesTheCulpritOfTheLongestEvent() {
    PinningEvent shorter = event(30, "com.acme.Short");
    PinningEvent longer = event(80, "com.acme.Slow");
    PinningReport report = new PinningReport(List.of(shorter, longer));
    Executable call = () -> PinningDetector.check(report);
    AssertionError error = assertThrows(AssertionError.class, call);
    assertEquals(PREFIX + "com.acme.Slow.hold(Slow.java:12)", error.getMessage());
  }

  @Test
  void checkAcceptsAnEmptyReport() {
    assertDoesNotThrow(() -> PinningDetector.check(new PinningReport(List.of())));
  }

  @Test
  void awaitRestoresTheInterruptFlag() throws InterruptedException {
    CountDownLatch release = new CountDownLatch(1);
    Thread blocked = Thread.ofVirtual().start(() -> awaitLatch(release));
    Thread.currentThread().interrupt();
    try {
      Executable call = () -> PinningDetector.await(blocked);
      PinningDetectorException error = assertThrows(PinningDetectorException.class, call);
      assertEquals(PinningDetectorException.INTERRUPTED, error.code());
      assertTrue(Thread.currentThread().isInterrupted());
    } finally {
      assertTrue(Thread.interrupted());
      release.countDown();
      blocked.join();
    }
  }

  @Test
  void deleteQuietlyToleratesBadFiles(@TempDir Path dir) throws IOException {
    PinningDetector.deleteQuietly(null);
    PinningDetector.deleteQuietly(dir.resolve("missing.jfr"));
    Path file = Files.createFile(dir.resolve("a.jfr"));
    PinningDetector.deleteQuietly(file);
    assertFalse(Files.exists(file));
    Path full = Files.createDirectory(dir.resolve("full"));
    Files.createFile(full.resolve("child"));
    PinningDetector.deleteQuietly(full);
    assertTrue(Files.exists(full));
  }
}
