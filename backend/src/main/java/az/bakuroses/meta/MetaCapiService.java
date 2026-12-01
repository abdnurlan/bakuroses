package az.bakuroses.meta;

import az.bakuroses.common.AppEnv;
import az.bakuroses.common.Times;
import az.bakuroses.orders.Order;
import az.bakuroses.orders.OrderItem;
import az.bakuroses.orders.OrderRepositories.OrderItemRepository;
import az.bakuroses.orders.OrderRepositories.OrderRepository;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

@Service
public class MetaCapiService {
  private static final Logger log = LoggerFactory.getLogger(MetaCapiService.class);
  private static final String DEFAULT_PIXEL_ID = "29846141741676110";
  private static final String DEFAULT_GRAPH_VERSION = "v24.0";
  private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
  private static final Locale AZ = Locale.forLanguageTag("az");

  record Config(String token, String testEventCode, String clientUrl, String pixelId, String graphVersion) {
  }

  private final AppEnv env;
  private final OrderRepository orders;
  private final OrderItemRepository orderItems;
  private final JsonMapper json;
  private final HttpClient http = HttpClient.newBuilder().connectTimeout(REQUEST_TIMEOUT).build();

  public MetaCapiService(AppEnv env, OrderRepository orders, OrderItemRepository orderItems, JsonMapper json) {
    this.env = env;
    this.orders = orders;
    this.orderItems = orderItems;
    this.json = json;
  }

  Config config() {
    String token = blankToNull(env.get("META_CAPI_TOKEN"));
    if (token == null) return null;

    String testEventCode = blankToNull(env.get("META_TEST_EVENT_CODE"));
    String clientUrl = env.get("CLIENT_URL", "https://bakuroses.az").replaceAll("/+$", "");

    if (clientUrl.matches("(?i)^https?://(localhost|127\\.0\\.0\\.1)(:\\d+)?$") && testEventCode == null) return null;

    String pixelId = blankToNull(env.get("META_PIXEL_ID"));
    String graphVersion = blankToNull(env.get("META_GRAPH_VERSION"));
    return new Config(token, testEventCode, clientUrl,
        pixelId != null ? pixelId : DEFAULT_PIXEL_ID,
        graphVersion != null ? graphVersion : DEFAULT_GRAPH_VERSION);
  }

  public static String sha256(String value) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  public static String normalizePhone(String raw) {
    String d = raw.replaceAll("\\D", "");
    if (d.startsWith("00")) d = d.substring(2);
    if (d.startsWith("994")) return d.length() == 12 ? d : null;
    if (d.startsWith("0") && d.length() == 10) return "994" + d.substring(1);
    if (d.length() == 9) return "994" + d;
    return d.length() >= 8 ? d : null;
  }

  static String normalizeName(String raw) {
    String v = raw.strip().toLowerCase(AZ).replaceAll("[^\\p{L}\\p{M}]", "");
    return v.isEmpty() ? null : v;
  }

  public static String clientIpOf(HttpServletRequest req) {
    String xff = req.getHeader("X-Forwarded-For");
    String first = xff == null ? null : xff.split(",")[0].strip();
    String ip = first != null && !first.isEmpty() ? first : null;
    if (ip == null) {
      String real = req.getHeader("X-Real-IP");
      ip = real != null && !real.strip().isEmpty() ? real.strip() : req.getRemoteAddr();
    }
    return ip == null ? null : ip.replaceFirst("^::ffff:", "");
  }

  @Async
  public void sendPurchase(String orderId) {
    Config cfg = config();
    if (cfg == null) return;

    try {
      Order order = orders.findById(orderId).orElse(null);

      if (order == null || !order.isMetaConsent()) return;

      if (orders.claimMetaPurchase(orderId, Times.now()) == 0) return;
      List<OrderItem> items = orderItems.findByOrderId(orderId);

      Map<String, Object> userData = new LinkedHashMap<>();
      String phone = normalizePhone(order.getCustomerPhone());
      if (phone != null) {
        userData.put("ph", List.of(sha256(phone)));
        userData.put("external_id", List.of(sha256(phone)));
      }
      String[] names = order.getCustomerName().strip().split("\\s+");
      String fn = names.length > 0 && !names[0].isEmpty() ? normalizeName(names[0]) : null;
      String ln = names.length > 1 ? normalizeName(names[names.length - 1]) : null;
      if (fn != null) userData.put("fn", List.of(sha256(fn)));
      if (ln != null) userData.put("ln", List.of(sha256(ln)));
      userData.put("ct", List.of(sha256("baku")));
      userData.put("country", List.of(sha256("az")));
      if (order.getClientIp() != null) userData.put("client_ip_address", order.getClientIp());
      if (order.getClientUserAgent() != null) userData.put("client_user_agent", order.getClientUserAgent());
      if (order.getMetaFbp() != null) userData.put("fbp", order.getMetaFbp());
      if (order.getMetaFbc() != null) userData.put("fbc", order.getMetaFbc());

      Map<String, Object> customData = new LinkedHashMap<>();
      customData.put("currency", "AZN");
      customData.put("value", order.getTotal());
      customData.put("content_type", "product");
      customData.put("content_ids", items.stream().map(OrderItem::getProductId).toList());
      customData.put("contents", items.stream().map(i -> {
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("id", i.getProductId());
        c.put("quantity", i.getQuantity());
        c.put("item_price", i.getPrice());
        return c;
      }).toList());
      customData.put("num_items", items.stream().mapToInt(OrderItem::getQuantity).sum());
      customData.put("order_id", order.getCode());

      Map<String, Object> event = new LinkedHashMap<>();
      event.put("event_name", "Purchase");
      event.put("event_time", System.currentTimeMillis() / 1000);
      event.put("event_id", "order-" + order.getId());
      event.put("action_source", "website");
      event.put("event_source_url", cfg.clientUrl() + "/az/success");
      event.put("user_data", userData);
      event.put("custom_data", customData);

      Map<String, Object> body = new LinkedHashMap<>();
      body.put("data", List.of(event));
      body.put("access_token", cfg.token());
      if (cfg.testEventCode() != null) body.put("test_event_code", cfg.testEventCode());

      HttpRequest req = HttpRequest.newBuilder(
              URI.create("https://graph.facebook.com/" + cfg.graphVersion() + "/" + cfg.pixelId() + "/events"))
          .timeout(REQUEST_TIMEOUT)
          .header("Content-Type", "application/json")
          .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body), StandardCharsets.UTF_8))
          .build();
      HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

      if (res.statusCode() < 200 || res.statusCode() >= 300) {
        String text = res.body() == null ? "" : res.body();
        log.warn("Meta CAPI error for order {}: {} {}", order.getCode(), res.statusCode(),
            text.length() > 500 ? text.substring(0, 500) : text);

        orders.releaseMetaPurchase(orderId);
        return;
      }

      log.info("📈 Meta CAPI Purchase sent: order {}, {} AZN{}", order.getCode(), order.getTotal(),
          cfg.testEventCode() != null ? " (test)" : "");
    } catch (Exception e) {
      if (e instanceof InterruptedException) Thread.currentThread().interrupt();
      log.error("Meta CAPI Purchase not sent for order {}: {}", orderId, e.getMessage());
      try {
        orders.releaseMetaPurchase(orderId);
      } catch (RuntimeException ignored) {
      }
    }
  }

  private static String blankToNull(String s) {
    return s == null || s.strip().isEmpty() ? null : s.strip();
  }
}
