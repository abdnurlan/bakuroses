package az.bakuroses.common;

import java.net.URI;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.JsonNode;

public final class Body {
  private final JsonNode node;
  private final List<Map<String, Object>> issues = new ArrayList<>();

  private Body(JsonNode node) {
    this.node = node;
    if (node == null || !node.isObject()) {
      addIssue(List.of(), "Expected object");
    }
  }

  public static Body of(JsonNode node) {
    return new Body(node);
  }

  public JsonNode node() {
    return node;
  }

  public boolean has(String field) {
    return node != null && node.isObject() && node.has(field);
  }

  private JsonNode raw(String field) {
    return has(field) ? node.get(field) : null;
  }

  public String string(String field, boolean required) {
    return string(field, required, -1, -1);
  }

  public String string(String field, boolean required, int min, int max) {
    JsonNode v = raw(field);
    if (v == null) {
      if (required) addIssue(List.of(field), "Required");
      return null;
    }
    if (!v.isString()) {
      addIssue(List.of(field), "Expected string, received " + typeOf(v));
      return null;
    }
    String s = v.asString();
    if (min >= 0 && s.length() < min) {
      addIssue(List.of(field), "String must contain at least " + min + " character(s)");
    }
    if (max >= 0 && s.length() > max) {
      addIssue(List.of(field), "String must contain at most " + max + " character(s)");
    }
    return s;
  }

  public String oneOf(String field, boolean required, String... allowed) {
    String s = string(field, required);
    if (s != null && !Arrays.asList(allowed).contains(s)) {
      addIssue(List.of(field), "Invalid enum value. Expected '" + String.join("' | '", allowed) + "', received '" + s + "'");
      return null;
    }
    return s;
  }

  public Instant datetime(String field, boolean required) {
    String s = string(field, required);
    return s == null ? null : parseDatetime(field, s);
  }

  private Instant parseDatetime(String field, String s) {
    try {
      if (!s.endsWith("Z")) throw new DateTimeParseException("no Z", s, 0);
      return Instant.parse(s);
    } catch (DateTimeParseException e) {
      addIssue(List.of(field), "Invalid datetime");
      return null;
    }
  }

  public Double number(String field, boolean required) {
    JsonNode v = raw(field);
    if (v == null) {
      if (required) addIssue(List.of(field), "Required");
      return null;
    }
    if (!v.isNumber()) {
      addIssue(List.of(field), "Expected number, received " + typeOf(v));
      return null;
    }
    return v.asDouble();
  }

  public Double positive(String field, boolean required) {
    Double d = number(field, required);
    if (d != null && d <= 0) {
      addIssue(List.of(field), "Number must be greater than 0");
    }
    return d;
  }

  public Double min(String field, boolean required, double min) {
    Double d = number(field, required);
    if (d != null && d < min) {
      addIssue(List.of(field), "Number must be greater than or equal to " + jsNumber(min));
    }
    return d;
  }

  public Integer integer(String field, boolean required) {
    JsonNode v = raw(field);
    if (v == null) {
      if (required) addIssue(List.of(field), "Required");
      return null;
    }
    if (!v.isNumber()) {
      addIssue(List.of(field), "Expected number, received " + typeOf(v));
      return null;
    }
    double d = v.asDouble();
    if (d != Math.rint(d) || Double.isInfinite(d)) {
      addIssue(List.of(field), "Expected integer, received float");
      return null;
    }
    return (int) d;
  }

  public Boolean bool(String field, boolean required) {
    JsonNode v = raw(field);
    if (v == null) {
      if (required) addIssue(List.of(field), "Required");
      return null;
    }
    if (!v.isBoolean()) {
      addIssue(List.of(field), "Expected boolean, received " + typeOf(v));
      return null;
    }
    return v.asBoolean();
  }

  public record Nullable<T>(boolean present, T value) {
  }

  public Nullable<Double> nullablePositive(String field) {
    if (!has(field)) return new Nullable<>(false, null);
    if (node.get(field).isNull()) return new Nullable<>(true, null);
    return new Nullable<>(true, positive(field, true));
  }

  public Nullable<Integer> nullablePositiveInt(String field) {
    if (!has(field)) return new Nullable<>(false, null);
    if (node.get(field).isNull()) return new Nullable<>(true, null);
    Integer i = integer(field, true);
    if (i != null && i <= 0) addIssue(List.of(field), "Number must be greater than 0");
    return new Nullable<>(true, i);
  }

  public Nullable<Instant> nullableDatetime(String field) {
    if (!has(field)) return new Nullable<>(false, null);
    if (node.get(field).isNull()) return new Nullable<>(true, null);
    return new Nullable<>(true, datetime(field, true));
  }

  public String imageUrl(String field, boolean required, String prefix, String message) {
    String s = string(field, required, 1, -1);
    if (s == null || s.isEmpty()) return s;
    if (s.startsWith(prefix) || isUrl(s)) return s;
    addIssue(List.of(field), message);
    return s;
  }

  private static boolean isUrl(String s) {
    try {
      URI uri = new URI(s);
      return uri.getScheme() != null && (uri.getHost() != null || uri.getSchemeSpecificPart() != null)
          && uri.isAbsolute();
    } catch (Exception e) {
      return false;
    }
  }

  public void requireAnyOf(String... fields) {
    if (node == null || !node.isObject()) return;
    for (String f : fields) {
      if (has(f)) return;
    }
    addIssue(List.of(), "At least one field is required");
  }

  public void addIssue(List<Object> path, String message) {
    Map<String, Object> issue = new LinkedHashMap<>();
    issue.put("code", "custom");
    issue.put("message", message);
    issue.put("path", path);
    issues.add(issue);
  }

  public boolean valid() {
    return issues.isEmpty();
  }

  public void throwIfInvalid() {
    if (!issues.isEmpty()) {
      throw new ApiException(HttpStatus.UNPROCESSABLE_CONTENT, "Validation failed", Map.of("issues", List.copyOf(issues)));
    }
  }

  private static String typeOf(JsonNode v) {
    if (v.isNull()) return "null";
    if (v.isString()) return "string";
    if (v.isNumber()) return "number";
    if (v.isBoolean()) return "boolean";
    if (v.isArray()) return "array";
    return "object";
  }

  public static String jsNumber(double d) {
    if (d == Math.rint(d) && !Double.isInfinite(d) && Math.abs(d) < 1e21) {
      return Long.toString((long) d);
    }
    return Double.toString(d);
  }
}
