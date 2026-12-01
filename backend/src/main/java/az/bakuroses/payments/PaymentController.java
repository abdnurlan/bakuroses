package az.bakuroses.payments;

import az.bakuroses.admin.AdminOnly;
import az.bakuroses.common.ApiException;
import az.bakuroses.common.AppEnv;
import az.bakuroses.orders.Order;
import az.bakuroses.orders.OrderRepositories.OrderRepository;
import az.bakuroses.payments.Payment.PaymentRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {
  private static final Logger log = LoggerFactory.getLogger(PaymentController.class);
  private static final Pattern ORDER_CODE = Pattern.compile("BR-[A-Z0-9]+-[A-Z0-9]+");
  private static final Pattern LOCALHOST = Pattern.compile("^http://localhost(:\\d+)?$");
  private static final List<String> LOCALES = List.of("az", "en", "ru");

  private final OrderRepository orders;
  private final PaymentRepository payments;
  private final PaymentReconcileService reconcile;
  private final AppEnv env;
  private final JsonMapper json;

  public PaymentController(OrderRepository orders, PaymentRepository payments, PaymentReconcileService reconcile,
      AppEnv env, JsonMapper json) {
    this.orders = orders;
    this.payments = payments;
    this.reconcile = reconcile;
    this.env = env;
    this.json = json;
  }

  @PostMapping("/callback")
  Map<String, Object> payriffCallback(@RequestBody(required = false) JsonNode body) {
    JsonNode payload = body == null ? null : body.get("payload");
    if (payload == null || !payload.isObject() || !truthy(payload.get("orderID"))) {
      throw ApiException.badRequest("Missing orderID");
    }

    JsonNode description = payload.get("orderDescription");
    Matcher m = description != null && description.isString() ? ORDER_CODE.matcher(description.asString()) : null;
    if (m == null || !m.find()) {
      log.error("Cannot extract order code from description: {}", description);
      throw ApiException.badRequest("Cannot extract order code");
    }

    String code = m.group();
    Order order = orders.findByCode(code).orElse(null);
    if (order == null) {
      log.error("Order not found for code: {}", code);
      throw ApiException.notFound("Order not found");
    }

    JsonNode amount = payload.get("purchaseAmountScr");
    PaymentReconcileService.SettleResult result = reconcile.settleOrderPayment(
        order.getId(),
        "APPROVED".equals(text(payload.get("orderStatus"))),
        amount != null && amount.isNumber() ? amount.asDouble() : 0.0,
        text(payload.get("orderID")));

    if (!result.ok()) {
      log.error("Payriff callback rejected: {}", result.reason());
      throw ApiException.badRequest(result.reason());
    }
    return Map.of("status", "ok");
  }

  @PostMapping("/chewick/callback")
  Map<String, Object> chewickCallback(@RequestBody(required = false) JsonNode body) {
    ChewickIds ids = extractChewickIds(body);

    if (ids.linkId() == null && ids.transactionId() == null) {
      String raw = body == null ? "undefined" : json.writeValueAsString(body);
      log.warn("Chewick callback without linkId/transactionId: {}", raw.length() > 500 ? raw.substring(0, 500) : raw);
      throw ApiException.badRequest("Cannot determine transaction");
    }

    String orderId = reconcile.findOrderByChewickIds(ids.linkId(), ids.transactionId());
    if (orderId == null) {
      log.warn("Chewick callback for unknown transaction: {}", ids);
      throw ApiException.notFound("Unknown transaction");
    }

    Map<String, Object> res = new LinkedHashMap<>();
    res.put("status", "ok");
    try {
      res.put("paymentStatus", reconcile.reconcileChewickPayment(orderId, ids.transactionId()).status());
    } catch (Exception e) {
      log.error("Chewick reconcile failed on callback: {}", e.getMessage());
      res.put("paymentStatus", "deferred");
    }
    return res;
  }

  record ChewickIds(String linkId, String transactionId) {
  }

  static ChewickIds extractChewickIds(JsonNode root) {
    if (root == null || !root.isObject()) return new ChewickIds(null, null);

    JsonNode src = root.has("data") && root.get("data").isObject() ? root.get("data") : root;
    return new ChewickIds(idField(src, root, "linkId"), idField(src, root, "transactionId"));
  }

  private static String idField(JsonNode src, JsonNode root, String key) {
    JsonNode v = src.has(key) && !src.get(key).isNull() ? src.get(key) : root.get(key);
    if (v == null || !v.isString() || v.asString().isBlank()) return null;
    return v.asString().strip();
  }

  @GetMapping("/callback")
  void paymentRedirect(@RequestParam(required = false) String locale, HttpServletResponse res) throws IOException {
    String clientUrl = env.get("CLIENT_URL", "https://bakuroses.az");
    String rawLocale = locale == null ? "" : locale.toLowerCase(Locale.ROOT);
    String lang = LOCALES.contains(rawLocale) ? rawLocale : "az";

    String cookieDomain = env.get("COOKIE_DOMAIN");
    cookieDomain = cookieDomain == null || cookieDomain.isBlank() ? null : cookieDomain.strip();

    ResponseCookie.ResponseCookieBuilder cookie = ResponseCookie.from("br_paid", "1")
        .httpOnly(true)

        .secure(!LOCALHOST.matcher(clientUrl).matches())
        .sameSite("Lax")
        .maxAge(Duration.ofMinutes(10))
        .path("/");
    if (cookieDomain != null) cookie.domain(cookieDomain);
    res.addHeader(HttpHeaders.SET_COOKIE, cookie.build().toString());

    res.sendRedirect(clientUrl + "/" + lang + "/success");
  }

  @GetMapping({"/chewick/redirect", "/chewick/callback"})
  void chewickRedirect(HttpServletRequest req, HttpServletResponse res) throws IOException {
    ObjectNode query = json.createObjectNode();
    req.getParameterMap().forEach((k, v) -> {
      if (v.length > 0) query.put(k, v[0]);
    });
    ChewickIds ids = extractChewickIds(query);
    if (ids.linkId() != null || ids.transactionId() != null) {
      CompletableFuture.runAsync(() -> {
        try {
          String orderId = reconcile.findOrderByChewickIds(ids.linkId(), ids.transactionId());
          if (orderId != null) reconcile.reconcileChewickPayment(orderId, ids.transactionId());
        } catch (Exception e) {
          log.error("Chewick redirect reconcile failed: {}", e.getMessage());
        }
      });
    }
    paymentRedirect(req.getParameter("locale"), res);
  }

  @AdminOnly
  @GetMapping("/{orderId}")
  Map<String, Object> get(@PathVariable String orderId) {
    Payment payment = payments.findByOrderId(orderId).orElseThrow(() -> ApiException.notFound("Payment not found"));
    Map<String, Object> jsonOut = payment.toJson();
    jsonOut.put("order", orders.findById(orderId).map(Order::toJson).orElse(null));
    return jsonOut;
  }

  @AdminOnly
  @GetMapping
  Map<String, Object> list(@RequestParam(required = false) String page, @RequestParam(required = false) String limit) {
    int p = page == null ? 1 : Integer.parseInt(page);
    int l = limit == null ? 20 : Integer.parseInt(limit);

    Page<Payment> result = payments.findAll(PageRequest.of(p - 1, l, Sort.by("createdAt").descending()));
    Map<String, Order> byId = orders.findAllById(result.getContent().stream().map(Payment::getOrderId).toList())
        .stream().collect(Collectors.toMap(Order::getId, Function.identity()));

    Map<String, Object> res = new LinkedHashMap<>();
    res.put("payments", result.getContent().stream().map(pay -> {
      Map<String, Object> m = pay.toJson();
      Order o = byId.get(pay.getOrderId());
      m.put("order", o == null ? null : o.toJson());
      return m;
    }).toList());
    res.put("total", result.getTotalElements());
    res.put("page", p);
    res.put("limit", l);
    return res;
  }

  private static boolean truthy(JsonNode v) {
    if (v == null || v.isNull()) return false;
    if (v.isString()) return !v.asString().isEmpty();
    if (v.isNumber()) return v.asDouble() != 0;
    if (v.isBoolean()) return v.asBoolean();
    return true;
  }

  private static String text(JsonNode v) {
    return v == null || v.isNull() ? null : v.asString();
  }
}
