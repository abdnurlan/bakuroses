package az.bakuroses.payments;

import az.bakuroses.common.AppEnv;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class PayriffClient {
  private static final String BASE_URL = "https://api.payriff.com/api/v3";

  public record CreateOrder(String internalOrderId, double amount, String currency, String description,
      String callbackUrl, String approveUrl, String cancelUrl, String declineUrl, String language) {
  }

  public record CreatedOrder(String payriffOrderId, String paymentUrl) {
  }

  private final AppEnv env;
  private final JsonMapper json;
  private final HttpClient http = HttpClient.newHttpClient();

  public PayriffClient(AppEnv env, JsonMapper json) {
    this.env = env;
    this.json = json;
  }

  public CreatedOrder createOrder(CreateOrder opts) throws IOException, InterruptedException {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("amount", opts.amount());
    body.put("currency", opts.currency());
    body.put("language", opts.language() != null ? opts.language() : "AZ");
    body.put("description", opts.description());
    body.put("callbackUrl", opts.callbackUrl());
    body.put("approveUrl", opts.approveUrl());
    body.put("cancelUrl", opts.cancelUrl());
    body.put("declineUrl", opts.declineUrl());
    body.put("operation", "PURCHASE");
    body.put("metadata", Map.of("internalOrderId", opts.internalOrderId()));

    HttpRequest req = HttpRequest.newBuilder(URI.create(BASE_URL + "/orders"))
        .header("Authorization", env.get("PAYRIFF_SECRET_KEY", ""))
        .header("Content-Type", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body), StandardCharsets.UTF_8))
        .build();

    HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    JsonNode node = json.readTree(res.body());

    String code = node.path("code").asString(null);
    String paymentUrl = node.path("payload").path("paymentUrl").asString(null);
    if (!"00000".equals(code) || paymentUrl == null || paymentUrl.isEmpty()) {
      throw new IllegalStateException("Payriff error: " + code + " — " + node.path("message").asString(null));
    }
    return new CreatedOrder(node.path("payload").path("orderId").asString(null), paymentUrl);
  }
}
