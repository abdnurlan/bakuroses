package az.bakuroses.common;

import java.security.SecureRandom;
import java.util.concurrent.atomic.AtomicInteger;

public final class Ids {
  private static final SecureRandom RANDOM = new SecureRandom();
  private static final AtomicInteger COUNTER = new AtomicInteger(RANDOM.nextInt(1_679_616));
  private static final String FINGERPRINT = pad(Long.toString(ProcessHandle.current().pid(), 36), 2)
      + pad(Integer.toString(hostHash(), 36), 2);

  private Ids() {
  }

  public static String cuid() {
    String time = Long.toString(System.currentTimeMillis(), 36);
    String count = pad(Integer.toString(Math.floorMod(COUNTER.getAndIncrement(), 1_679_616), 36), 4);
    String random = pad(Long.toString(Integer.toUnsignedLong(RANDOM.nextInt()) % 1_679_616L, 36), 4)
        + pad(Long.toString(Integer.toUnsignedLong(RANDOM.nextInt()) % 1_679_616L, 36), 4);
    return "c" + pad(time, 8) + count + FINGERPRINT + random;
  }

  private static int hostHash() {
    String host = System.getenv().getOrDefault("HOSTNAME", "bakuroses");
    int sum = host.length() + 36;
    for (char c : host.toCharArray()) sum += c;
    return Math.floorMod(sum, 1296);
  }

  private static String pad(String s, int size) {
    if (s.length() >= size) return s.substring(s.length() - size);
    return "0".repeat(size - s.length()) + s;
  }
}
