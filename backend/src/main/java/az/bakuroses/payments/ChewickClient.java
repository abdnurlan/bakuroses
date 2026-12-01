package az.bakuroses.payments;

import az.bakuroses.payments.PaymentConfig.ChewickConfig;
import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@Component
public class ChewickClient {
  private static final Logger log = LoggerFactory.getLogger(ChewickClient.class);
  private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(15);
  private static final long DEFAULT_TOKEN_LIFETIME_MS = 45L * 60 * 1000;

  public record LineItem(String name, long amount, int quantity, String imageUrl) {
  }

  public record PaymentLink(String id, String paymentUrl) {
  }

  public record Transaction(String transactionId, String status, String description) {
  }

  public static class ChewickException extends RuntimeException {
    private final Integer httpStatus;

    public ChewickException(String message, Integer httpStatus) {
      super(message);
      this.httpStatus = httpStatus;
    }

    public Integer httpStatus() {
      return httpStatus;
    }
  }

  private final PaymentConfig config;
  private final JsonMapper json;
  private final HttpClient http = HttpClient.newBuilder().connectTimeout(REQUEST_TIMEOUT).build();

  private final Object sessionLock = new Object();
  private volatile String cachedToken;
  private volatile long cachedTokenExpiresAt;

  public ChewickClient(PaymentConfig config, JsonMapper json) {
    this.config = config;
    this.json = json;
  }

  static long tokenLifetimeMs(String jwt) {
    try {
      String[] parts = jwt.split("\\.");
      String payload = new String(Base64.getUrlDecoder().decode(parts[1].replace('+', '-').replace('/', '_')
          .replace("=", "")), StandardCharsets.UTF_8);
      JsonNode exp = JsonMapper.builder().build().readTree(payload).get("exp");
      if (exp == null || !exp.isNumber() || exp.asDouble() == 0) return DEFAULT_TOKEN_LIFETIME_MS;
      long remaining = (long) (exp.asDouble() * 1000) - System.currentTimeMillis() - 60_000;
      return remaining > 0 ? remaining : DEFAULT_TOKEN_LIFETIME_MS;
    } catch (RuntimeException e) {
      return DEFAULT_TOKEN_LIFETIME_MS;
    }
  }

  private HttpRequest.Builder request(ChewickConfig cfg, String path) {
    HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(cfg.baseUrl() + path)).timeout(REQUEST_TIMEOUT);
    if (!cfg.apiKey().isEmpty()) b.header("X-Api-key", cfg.apiKey());
    return b;
  }

  private String login() throws IOException, InterruptedException {
    ChewickConfig cfg = config.chewick();
    Map<String, String> creds = new LinkedHashMap<>();
    creds.put("username", cfg.username());
    creds.put("password", cfg.password());

    HttpResponse<String> res = http.send(request(cfg, "/v1/merchant/login")
        .header("Content-Type", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(creds)))
        .build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

    JsonNode body = safeJson(res.body());
    JsonNode data = body == null ? null : body.get("data");
    if (!ok(res) || data == null || !data.isString() || data.asString().isEmpty()) {
      String message = body != null && body.hasNonNull("message") ? body.get("message").asString() : "no token in response";
      throw new ChewickException("Chewick login failed (HTTP " + res.statusCode() + "): " + message, res.statusCode());
    }
    return data.asString();
  }

  private String token() throws IOException, InterruptedException {
    String token = cachedToken;
    if (token != null && cachedTokenExpiresAt > System.currentTimeMillis()) return token;

    synchronized (sessionLock) {
      if (cachedToken != null && cachedTokenExpiresAt > System.currentTimeMillis()) return cachedToken;
      String fresh = login();
      cachedTokenExpiresAt = System.currentTimeMillis() + tokenLifetimeMs(fresh);
      cachedToken = fresh;
      return fresh;
    }
  }

  public void invalidateSession() {
    cachedToken = null;
  }

  @PreDestroy
  public void logout() {
    String token = cachedToken;
    if (token == null) return;
    cachedToken = null;
    try {
      ChewickConfig cfg = config.chewick();
      http.send(request(cfg, "/v1/merchant/logout")
          .header("X-Access-Token", "Bearer " + token)
          .POST(HttpRequest.BodyPublishers.noBody())
          .build(), HttpResponse.BodyHandlers.discarding());
    } catch (Exception e) {
      log.warn("Chewick logout failed (ignored): {}", e.getMessage());
    }
  }

  private JsonNode safeJson(String text) {
    if (text == null || text.isEmpty()) return null;
    try {
      return json.readTree(text);
    } catch (RuntimeException e) {
      ObjectNode node = json.createObjectNode();
      node.put("message", text.length() > 300 ? text.substring(0, 300) : text);
      return node;
    }
  }

  private static boolean ok(HttpResponse<?> res) {
    return res.statusCode() >= 200 && res.statusCode() < 300;
  }

  private JsonNode authed(String path, String method, Object body, boolean retryOnAuthError)
      throws IOException, InterruptedException {
    ChewickConfig cfg = config.chewick();
    String token = token();

    HttpRequest.Builder b = request(cfg, path)
        .header("Content-Type", "application/json")
        .header("X-Access-Token", "Bearer " + token);
    if (method.equals("POST")) {
      b.POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body), StandardCharsets.UTF_8));
    } else {
      b.GET();
    }
    HttpResponse<String> res = http.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

    if ((res.statusCode() == 401 || res.statusCode() == 403) && retryOnAuthError) {
      invalidateSession();
      return authed(path, method, body, false);
    }

    JsonNode parsed = safeJson(res.body());
    if (!ok(res)) {
      String message = parsed != null && parsed.isObject() && parsed.hasNonNull("message")
          ? parsed.get("message").asString() : "HTTP " + res.statusCode();
      throw new ChewickException("Chewick " + path + " failed: " + message, res.statusCode());
    }

    if (parsed != null && parsed.isObject() && parsed.has("data")) return parsed.get("data");
    return parsed;
  }

  public PaymentLink createPaymentLink(String name, List<LineItem> items) throws IOException, InterruptedException {
    ChewickConfig cfg = config.chewick();

    List<Map<String, Object>> lines = items.stream().map(i -> {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("name", i.name());
      m.put("amount", i.amount());
      m.put("quantity", i.quantity());
      if (i.imageUrl() != null) m.put("imageUrl", i.imageUrl());
      return m;
    }).toList();

    Map<String, Object> body = new LinkedHashMap<>();
    body.put("name", name);

    body.put("linkType", "DYNAMIC");
    body.put("transactionCountLimit", 1);
    body.put("validTo", LocalDate.now(ZoneOffset.UTC).plusDays(cfg.linkValidDays()).toString());
    body.put("items", lines);

    JsonNode link = authed("/v1/payment/links", "POST", body, true);
    String id = link == null ? null : text(link, "id");
    String paymentUrl = link == null ? null : text(link, "paymentUrl");
    if (id == null || id.isEmpty() || paymentUrl == null || paymentUrl.isEmpty()) {
      throw new ChewickException("Chewick returned a payment link without id/paymentUrl", null);
    }
    return new PaymentLink(id, paymentUrl);
  }

  public Transaction getTransactionStatus(String id) throws IOException, InterruptedException {
    JsonNode tx = authed("/v1/payment/transactions/" + URLEncoder.encode(id, StandardCharsets.UTF_8).replace("+", "%20")
        + "/status", "GET", null, true);
    String status = tx == null ? null : text(tx, "status");
    if (status == null || status.isEmpty()) {
      throw new ChewickException("Chewick status response for " + id + " has no status field", null);
    }
    return new Transaction(text(tx, "transactionId"), status, text(tx, "description"));
  }

  private static String text(JsonNode node, String field) {
    JsonNode v = node.get(field);
    return v == null || v.isNull() ? null : v.asString();
  }
}
