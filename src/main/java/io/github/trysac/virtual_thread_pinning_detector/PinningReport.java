package io.github.trysac.virtual_thread_pinning_detector;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** The pinning events recorded while an action ran, longest first. */
public final class PinningReport {

  /** The most events a report keeps; the longest ones win when there are more. */
  public static final int MAX_EVENTS = 10_000;

  private final List<PinningEvent> events;

  /**
   * Creates a report from events, sorted longest first and capped at {@link #MAX_EVENTS}.
   *
   * @param events the events of the report
   * @throws NullPointerException when the list or one of its events is null
   */
  public PinningReport(List<PinningEvent> events) {
    List<PinningEvent> copy = List.copyOf(Objects.requireNonNull(events, "events"));
    Comparator<PinningEvent> order = Comparator.comparing(PinningEvent::duration).reversed();
    this.events = copy.stream().sorted(order).limit(MAX_EVENTS).toList();
  }

  static PinningReport filtered(List<PinningEvent> events, Duration threshold) {
    Objects.requireNonNull(threshold, "threshold");
    List<PinningEvent> kept = new ArrayList<>();
    for (PinningEvent event : List.copyOf(events)) {
      if (event.duration().compareTo(threshold) >= 0) {
        kept.add(event);
      }
    }
    return new PinningReport(kept);
  }

  /**
   * Returns the events, longest first.
   *
   * @return an unmodifiable list of events
   */
  public List<PinningEvent> events() {
    return events;
  }

  /**
   * Tells whether at least one pinning event was recorded.
   *
   * @return true when the report has events
   */
  public boolean hasPinning() {
    return !events.isEmpty();
  }

  /**
   * Returns the longest event.
   *
   * @return the longest event, or empty when nothing was pinned
   */
  public Optional<PinningEvent> longest() {
    return events.stream().findFirst();
  }

  @Override
  public boolean equals(Object other) {
    if (!(other instanceof PinningReport that)) {
      return false;
    }
    return events.equals(that.events);
  }

  @Override
  public int hashCode() {
    return events.hashCode();
  }

  @Override
  public String toString() {
    return "PinningReport[events=" + events.size() + "]";
  }
}
