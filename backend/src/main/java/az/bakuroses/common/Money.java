package az.bakuroses.common;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class Money {
  private Money() {
  }

  public static double round2(double x) {
    return new BigDecimal(x).setScale(2, RoundingMode.HALF_UP).doubleValue();
  }

  public static long toQapik(double azn) {
    return Math.round(azn * 100);
  }
}
