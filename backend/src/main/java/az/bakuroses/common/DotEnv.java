package az.bakuroses.common;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class DotEnv {
  private DotEnv() {
  }

  public static Map<String, Object> load(Path file) {
    Map<String, Object> values = new LinkedHashMap<>();
    if (!Files.isRegularFile(file)) return values;

    try {
      for (String raw : Files.readAllLines(file, StandardCharsets.UTF_8)) {
        String line = raw.strip();
        if (line.isEmpty() || line.startsWith("#")) continue;
        if (line.startsWith("export ")) line = line.substring(7).strip();

        int eq = line.indexOf('=');
        if (eq <= 0) continue;
        String key = line.substring(0, eq).strip();
        String value = line.substring(eq + 1).strip();

        if (value.length() >= 2
            && (value.charAt(0) == '"' || value.charAt(0) == '\'')
            && value.charAt(value.length() - 1) == value.charAt(0)) {
          value = value.substring(1, value.length() - 1);
        } else {
          int comment = value.indexOf(" #");
          if (comment >= 0) value = value.substring(0, comment).strip();
        }
        values.put(key, value);
      }
    } catch (IOException e) {
      throw new IllegalStateException("Cannot read " + file, e);
    }
    return values;
  }
}
