package io.github.trysac.virtual_thread_pinning_detector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Tests of {@link PinningReport}. */
class PinningReportTest {

  private static final StackTraceElement FRAME =
      new StackTraceElement("com.acme.Slow", "hold", "Slow.java", 12);

  private static PinningEvent event(long millis) {
    return new PinningEvent(Duration.ofMillis(millis), List.of(FRAME));
  }

  private static List<Long> millisOf(PinningReport report) {
    return report.events().stream().map(e -> e.duration().toMillis()).toList();
  }

  @Test
  void sortsEventsLongestFirst() {
    PinningReport report = new PinningReport(List.of(event(10), event(50), event(30)));
    assertEquals(List.of(50L, 30L, 10L), millisOf(report));
    assertTrue(report.hasPinning());
    assertEquals(50L, report.longest().orElseThrow().duration().toMillis());
  }

  @Test
  void emptyReportHasNoPinning() {
    PinningReport report = new PinningReport(List.of());
    assertEquals(0, report.events().size());
    assertFalse(report.hasPinning());
    assertTrue(report.longest().isEmpty());
  }

  @Test
  void filteredDropsEventsShorterThanTheThreshold() {
    List<PinningEvent> all = List.of(event(10), event(20), event(30));
    PinningReport report = PinningReport.filtered(all, Duration.ofMillis(20));
    assertEquals(List.of(30L, 20L), millisOf(report));
  }

  @Test
  void keepsAtMostTheLongestEvents() {
    List<PinningEvent> all = new ArrayList<>();
    for (int i = 1; i <= PinningReport.MAX_EVENTS + 1; i++) {
      all.add(event(i));
    }
    PinningReport report = new PinningReport(all);
    assertEquals(PinningReport.MAX_EVENTS, report.events().size());
    assertEquals(PinningReport.MAX_EVENTS + 1L, millisOf(report).get(0));
    assertEquals(2L, millisOf(report).get(PinningReport.MAX_EVENTS - 1));
  }

  @Test
  void validatesArgumentsAndIsImmutable() {
    assertThrows(NullPointerException.class, () -> new PinningReport(null));
    List<PinningEvent> events = List.of(event(1));
    assertThrows(NullPointerException.class, () -> PinningReport.filtered(events, null));
    PinningReport report = new PinningReport(events);
    assertThrows(UnsupportedOperationException.class, () -> report.events().add(event(2)));
  }

  @Test
  void equalsHashCodeAndToStringFollowTheEvents() {
    PinningReport first = new PinningReport(List.of(event(10)));
    PinningReport same = new PinningReport(List.of(event(10)));
    PinningReport other = new PinningReport(List.of(event(20)));
    assertEquals(first, same);
    assertEquals(first.hashCode(), same.hashCode());
    assertNotEquals(first, other);
    assertNotEquals(first, "report");
    assertEquals("PinningReport[events=1]", first.toString());
  }
}
