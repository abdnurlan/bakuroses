package az.bakuroses.common;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

public final class Times {
  private Times() {
  }

  public static Instant now() {
    return Instant.now().truncatedTo(ChronoUnit.MILLIS);
  }
}
