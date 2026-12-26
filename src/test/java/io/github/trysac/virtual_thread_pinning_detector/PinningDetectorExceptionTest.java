package io.github.trysac.virtual_thread_pinning_detector;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.io.IOException;
import org.junit.jupiter.api.Test;

/** Tests of {@link PinningDetectorException}. */
class PinningDetectorExceptionTest {

  @Test
  void factoriesCarryStableCodesAndCauses() {
    Throwable cause = new IOException("disk");
    PinningDetectorException recording = PinningDetectorException.recordingFailed(cause);
    assertEquals("PINNING_RECORDING_FAILED", recording.code());
    assertSame(cause, recording.getCause());
    PinningDetectorException interrupted = PinningDetectorException.interrupted(cause);
    assertEquals("PINNING_INTERRUPTED", interrupted.code());
    PinningDetectorException action = PinningDetectorException.actionFailed(cause);
    assertEquals("PINNING_ACTION_FAILED", action.code());
    assertEquals("the action failed", action.getMessage());
  }
}
