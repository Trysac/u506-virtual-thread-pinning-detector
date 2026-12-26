package io.github.trysac.virtual_thread_pinning_detector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import jdk.jfr.Event;
import jdk.jfr.Name;
import jdk.jfr.Recording;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;

/** Tests of the Flight Recorder reader, driven by custom events so they run on every JDK. */
public final class JfrPinningSourceTest {

  /** Stand-in for the pinning event. */
  @Name("test.Probe")
  public static final class ProbeEvent extends Event {}

  /** An event the reader must ignore. */
  @Name("test.Other")
  public static final class OtherEvent extends Event {}

  private static void commitProbe() {
    ProbeEvent event = new ProbeEvent();
    event.begin();
    event.commit();
  }

  @Test
  void readsOnlyTheRequestedEventOfTheRequestedThread(@TempDir Path dir) throws Exception {
    Path file = dir.resolve("probe.jfr");
    try (Recording recording = new Recording()) {
      recording.enable("test.Probe").withThreshold(Duration.ZERO).withStackTrace();
      recording.enable("test.Other").withThreshold(Duration.ZERO).withStackTrace();
      recording.start();
      commitProbe();
      new OtherEvent().commit();
      Thread other = new Thread(JfrPinningSourceTest::commitProbe);
      other.start();
      other.join();
      recording.stop();
      recording.dump(file);
    }
    long id = Thread.currentThread().threadId();
    List<PinningEvent> events = JfrPinningSource.readEvents(file, id, "test.Probe");
    assertEquals(1, events.size());
    PinningEvent event = events.get(0);
    assertFalse(event.stackTrace().isEmpty());
    assertFalse(event.duration().isNegative());
    assertTrue(event.culprit().contains("JfrPinningSourceTest"));
    assertEquals(1, JfrPinningSource.readEvents(file, id, "test.Other").size());
    assertTrue(JfrPinningSource.readEvents(file, id).isEmpty());
  }

  @Test
  void anUnreadableFileIsATypedError(@TempDir Path dir) {
    Path missing = dir.resolve("none.jfr");
    Executable call = () -> JfrPinningSource.readEvents(missing, 1L);
    PinningDetectorException error = assertThrows(PinningDetectorException.class, call);
    assertEquals(PinningDetectorException.RECORDING_FAILED, error.code());
  }

  @Test
  void derivesTheFileNameFromTheOutermostClass() {
    assertEquals("Foo.java", JfrPinningSource.fileNameOf("com.acme.Foo"));
    assertEquals("Foo.java", JfrPinningSource.fileNameOf("com.acme.Foo$Inner"));
    assertEquals("Foo.java", JfrPinningSource.fileNameOf("com.acme.Foo$$Lambda/0x1"));
    assertEquals("Foo.java", JfrPinningSource.fileNameOf("Foo"));
    assertNull(JfrPinningSource.fileNameOf("com.acme.$Weird"));
    assertNull(JfrPinningSource.fileNameOf(""));
  }
}
