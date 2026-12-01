package az.bakuroses.common;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

@Component
public class AppEnv {
  private final Environment env;

  public AppEnv(Environment env) {
    this.env = env;
  }

  public String get(String key) {
    return env.getProperty(key);
  }

  public String get(String key, String fallback) {
    String value = env.getProperty(key);
    return value != null ? value : fallback;
  }

  public boolean isProduction() {
    return "production".equals(get("NODE_ENV"));
  }
}
