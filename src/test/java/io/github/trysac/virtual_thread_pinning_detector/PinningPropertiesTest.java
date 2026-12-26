package io.github.trysac.virtual_thread_pinning_detector;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;

/** Property tests of the report and culprit logic against simple oracles. */
class PinningPropertiesTest {

  private static final StackTraceElement APP =
      new StackTraceElement("com.acme.Slow", "hold", "Slow.java", 12);
  private static final List<String> JDK = List.of("java.util.A", "jdk.x.B", "sun.y.C");
  private static final List<String> APPS = List.of("javax.swing.A", "com.acme.Z", "jdkish.Q");

  @Property
  void reportEqualsTheSortedFilteredOracle(@ForAll long seed) {
    Random random = new Random(seed);
    long thresholdMillis = 1L + random.nextInt(500);
    List<PinningEvent> events = new ArrayList<>();
    List<Long> expected = new ArrayList<>();
    int count = random.nextInt(40);
    for (int i = 0; i < count; i++) {
      long millis = random.nextInt(1000);
      events.add(new PinningEvent(Duration.ofMillis(millis), List.of(APP)));
      if (millis >= thresholdMillis) {
        expected.add(millis);
      }
    }
    expected.sort(Comparator.reverseOrder());
    PinningReport report = PinningReport.filtered(events, Duration.ofMillis(thresholdMillis));
    List<Long> actual = report.events().stream().map(e -> e.duration().toMillis()).toList();
    assertEquals(expected, actual);
    assertEquals(!expected.isEmpty(), report.hasPinning());
  }

  @Property
  void culpritIsTheFirstApplicationFrame(@ForAll long seed) {
    Random random = new Random(seed);
    List<StackTraceElement> frames = new ArrayList<>();
    String expected = PinningEvent.UNKNOWN_CULPRIT;
    int count = random.nextInt(8);
    for (int i = 0; i < count; i++) {
      boolean application = random.nextBoolean();
      List<String> pool = application ? APPS : JDK;
      String className = pool.get(random.nextInt(pool.size()));
      frames.add(new StackTraceElement(className, "run", "F.java", i));
      if (application && expected.equals(PinningEvent.UNKNOWN_CULPRIT)) {
        expected = className + ".run(F.java:" + i + ")";
      }
    }
    PinningEvent event = new PinningEvent(Duration.ofMillis(1), frames);
    assertEquals(expected, event.culprit());
  }
}
