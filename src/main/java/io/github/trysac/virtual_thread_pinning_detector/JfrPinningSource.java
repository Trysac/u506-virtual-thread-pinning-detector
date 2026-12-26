package io.github.trysac.virtual_thread_pinning_detector;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordedFrame;
import jdk.jfr.consumer.RecordedMethod;
import jdk.jfr.consumer.RecordedStackTrace;
import jdk.jfr.consumer.RecordedThread;
import jdk.jfr.consumer.RecordingFile;

/** Reads pinning events of one thread from a Flight Recorder file. */
final class JfrPinningSource {

  static final String EVENT_NAME = "jdk.VirtualThreadPinned";
  static final int MAX_FRAMES = 256;

  private JfrPinningSource() {}

  static List<PinningEvent> readEvents(Path file, long threadId) {
    return readEvents(file, threadId, EVENT_NAME);
  }

  static List<PinningEvent> readEvents(Path file, long threadId, String eventName) {
    List<PinningEvent> result = new ArrayList<>();
    try (RecordingFile recording = new RecordingFile(file)) {
      while (recording.hasMoreEvents()) {
        RecordedEvent event = recording.readEvent();
        if (matches(event, threadId, eventName)) {
          result.add(toEvent(event));
        }
      }
    } catch (IOException e) {
      throw PinningDetectorException.recordingFailed(e);
    }
    return result;
  }

  private static boolean matches(RecordedEvent event, long threadId, String eventName) {
    RecordedThread thread = event.getThread();
    return eventName.equals(event.getEventType().getName())
        && thread != null
        && thread.getJavaThreadId() == threadId;
  }

  static PinningEvent toEvent(RecordedEvent event) {
    List<StackTraceElement> frames = new ArrayList<>();
    RecordedStackTrace trace = event.getStackTrace();
    if (trace != null) {
      for (RecordedFrame frame : trace.getFrames()) {
        if (frames.size() >= MAX_FRAMES) {
          break;
        }
        frames.add(toFrame(frame));
      }
    }
    return new PinningEvent(event.getDuration(), frames);
  }

  private static StackTraceElement toFrame(RecordedFrame frame) {
    RecordedMethod method = frame.getMethod();
    String className = method.getType().getName();
    String file = fileNameOf(className);
    int line = frame.getLineNumber();
    return new StackTraceElement(className, method.getName(), file, line);
  }

  /** Derives the source file name from the outermost class, since JFR frames carry none. */
  static String fileNameOf(String className) {
    String simple = className.substring(className.lastIndexOf('.') + 1);
    int dollar = simple.indexOf('$');
    if (dollar >= 0) {
      simple = simple.substring(0, dollar);
    }
    return simple.isEmpty() ? null : simple + ".java";
  }
}
