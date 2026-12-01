package az.bakuroses.orders;

import java.security.SecureRandom;
import java.util.Locale;

public final class OrderCode {
  private static final SecureRandom RANDOM = new SecureRandom();
  private static final String ALPHABET = "0123456789abcdefghijklmnopqrstuvwxyz";

  private OrderCode() {
  }

  public static String generate() {
    String timestamp = Long.toString(System.currentTimeMillis(), 36).toUpperCase(Locale.ROOT);
    StringBuilder random = new StringBuilder(4);
    for (int i = 0; i < 4; i++) random.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
    return "BR-" + timestamp + "-" + random.toString().toUpperCase(Locale.ROOT);
  }
}
