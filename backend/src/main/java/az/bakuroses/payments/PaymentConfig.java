package az.bakuroses.payments;

import az.bakuroses.common.AppEnv;
import jakarta.annotation.PostConstruct;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class PaymentConfig {
  private static final Logger log = LoggerFactory.getLogger(PaymentConfig.class);

  public static final List<String> ONLINE_PROVIDERS = List.of("payriff", "chewick");

  public record ChewickConfig(String env, String baseUrl, String username, String password, String apiKey,
      int linkValidDays, int pollIntervalSeconds, int pollMaxAgeMinutes) {
  }

  private final AppEnv env;

  public PaymentConfig(AppEnv env) {
    this.env = env;
  }

  public String activeProvider() {
    String raw = env.get("PAYMENT_PROVIDER", "payriff").trim().toLowerCase(Locale.ROOT);
    if (!raw.equals("payriff") && !raw.equals("chewick")) {
      throw new IllegalStateException("Invalid PAYMENT_PROVIDER=\"" + raw + "\" (expected \"payriff\" or \"chewick\")");
    }
    return raw;
  }

  public ChewickConfig chewick() {
    String chewickEnv = env.get("CHEWICK_ENV", "uat").trim().toLowerCase(Locale.ROOT);
    if (!chewickEnv.equals("uat") && !chewickEnv.equals("prod")) {
      throw new IllegalStateException("Invalid CHEWICK_ENV=\"" + chewickEnv + "\" (expected \"uat\" or \"prod\")");
    }

    String username = env.get("CHEWICK_USERNAME", "");
    String password = env.get("CHEWICK_PASSWORD", "");
    if (username.isEmpty() || password.isEmpty()) {
      throw new IllegalStateException("CHEWICK_USERNAME and CHEWICK_PASSWORD are required when PAYMENT_PROVIDER=chewick");
    }

    String apiKey = env.get("CHEWICK_API_KEY", "").trim();
    if (chewickEnv.equals("prod") && apiKey.isEmpty()) {
      throw new IllegalStateException("CHEWICK_API_KEY is required when CHEWICK_ENV=prod");
    }

    String defaultBase = chewickEnv.equals("prod") ? "https://merchant-gw.chewick.com" : "https://merchant-gw.uat.chewick.com";
    return new ChewickConfig(
        chewickEnv,
        env.get("CHEWICK_BASE_URL", defaultBase).replaceAll("/+$", ""),
        username,
        password,
        apiKey,
        positiveInt(env.get("CHEWICK_LINK_VALID_DAYS"), 1),
        positiveInt(env.get("CHEWICK_POLL_INTERVAL_SECONDS"), 30),
        positiveInt(env.get("CHEWICK_POLL_MAX_AGE_MINUTES"), 180));
  }

  static int positiveInt(String raw, int fallback) {
    if (raw == null || raw.isBlank()) return fallback;
    try {
      double n = Double.parseDouble(raw.trim());
      return Double.isFinite(n) && n > 0 ? (int) Math.floor(n) : fallback;
    } catch (NumberFormatException e) {
      return fallback;
    }
  }

  @PostConstruct
  void assertPaymentConfig() {
    String provider = activeProvider();

    if (provider.equals("payriff") && env.get("PAYRIFF_SECRET_KEY") == null) {
      throw new IllegalStateException("PAYRIFF_SECRET_KEY is required when PAYMENT_PROVIDER=payriff");
    }

    if (provider.equals("chewick")) {
      ChewickConfig cfg = chewick();
      log.info("💳 Payment provider: chewick ({}) → {}", cfg.env(), cfg.baseUrl());
      if (cfg.env().equals("uat")) {
        log.info("   ⚠️  Chewick UAT — no real money moves through this environment.");
      }
      return;
    }

    log.info("💳 Payment provider: payriff");
  }
}
