package io.github.trysac.virtual_thread_pinning_detector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests of {@link PinningEvent}. */
class PinningEventTest {

  private static StackTraceElement frame(String cls, String method, String file, int line) {
    return new StackTraceElement(cls, method, file, line);
  }

  private static PinningEvent event(long millis, StackTraceElement... frames) {
    return new PinningEvent(Duration.ofMillis(millis), List.of(frames));
  }

  @Test
  void culpritIsTheFirstFrameOutsideTheJdkPackages() {
    StackTraceElement jdk = frame("jdk.internal.misc.VirtualThreads", "park", "V.java", 1);
    StackTraceElement java = frame("java.lang.Thread", "sleep", "Thread.java", 2);
    StackTraceElement sun = frame("sun.nio.ch.Foo", "bar", "Foo.java", 3);
    StackTraceElement app = frame("com.acme.Slow", "hold", "Slow.java", 12);
    StackTraceElement later = frame("com.acme.Other", "run", "Other.java", 7);
    PinningEvent event = event(30, jdk, java, sun, app, later);
    assertEquals("com.acme.Slow.hold(Slow.java:12)", event.culprit());
  }

  @Test
  void neighbouringPackageNamesAreNotTreatedAsTheJdk() {
    StackTraceElement javax = frame("javax.swing.JFrame", "show", "JFrame.java", 5);
    assertEquals("javax.swing.JFrame.show(JFrame.java:5)", event(10, javax).culprit());
    StackTraceElement jdkish = frame("jdkish.Tool", "go", "Tool.java", 9);
    assertEquals("jdkish.Tool.go(Tool.java:9)", event(10, jdkish).culprit());
  }

  @Test
  void culpritIsUnknownWithoutAnyApplicationFrame() {
    assertEquals(PinningEvent.UNKNOWN_CULPRIT, event(10).culprit());
    StackTraceElement java = frame("java.lang.Thread", "sleep", "Thread.java", 2);
    assertEquals(PinningEvent.UNKNOWN_CULPRIT, event(10, java).culprit());
  }

  @Test
  void formatsFramesWithAndWithoutLocation() {
    StackTraceElement nativeFrame = frame("a.B", "m", "B.java", -2);
    assertEquals("a.B.m(Native Method)", PinningEvent.formatFrame(nativeFrame));
    StackTraceElement noFile = frame("a.B", "m", null, 5);
    assertEquals("a.B.m(Unknown Source)", PinningEvent.formatFrame(noFile));
    StackTraceElement noLine = frame("a.B", "m", "B.java", -1);
    assertEquals("a.B.m(B.java)", PinningEvent.formatFrame(noLine));
    StackTraceElement full = frame("a.B", "m", "B.java", 5);
    assertEquals("a.B.m(B.java:5)", PinningEvent.formatFrame(full));
  }

  @Test
  void validatesArguments() {
    List<StackTraceElement> frames = List.of();
    assertThrows(NullPointerException.class, () -> new PinningEvent(null, frames));
    assertThrows(NullPointerException.class, () -> new PinningEvent(Duration.ZERO, null));
    Duration negative = Duration.ofMillis(-1);
    assertThrows(IllegalArgumentException.class, () -> new PinningEvent(negative, frames));
  }

  @Test
  void copiesTheStackTraceDefensively() {
    StackTraceElement app = frame("com.acme.Slow", "hold", "Slow.java", 12);
    List<StackTraceElement> mutable = new ArrayList<>();
    mutable.add(app);
    PinningEvent event = new PinningEvent(Duration.ofMillis(5), mutable);
    mutable.clear();
    assertEquals(1, event.stackTrace().size());
    assertEquals(Duration.ofMillis(5), event.duration());
    assertThrows(UnsupportedOperationException.class, () -> event.stackTrace().add(app));
  }

  @Test
  void equalsHashCodeAndToStringFollowTheContent() {
    StackTraceElement app = frame("com.acme.Slow", "hold", "Slow.java", 12);
    PinningEvent first = event(10, app);
    PinningEvent same = event(10, app);
    assertEquals(first, same);
    assertEquals(first.hashCode(), same.hashCode());
    assertNotEquals(first, event(11, app));
    assertNotEquals(first, event(10));
    assertNotEquals(first, "event");
    assertTrue(first.toString().contains("com.acme.Slow.hold(Slow.java:12)"));
  }
}
