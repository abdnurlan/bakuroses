package az.bakuroses.orders;

import az.bakuroses.admin.AdminOnly;
import az.bakuroses.catalog.CatalogRepositories.ProductRepository;
import az.bakuroses.catalog.Product;
import az.bakuroses.common.ApiException;
import az.bakuroses.common.AppEnv;
import az.bakuroses.common.Body;
import az.bakuroses.common.Money;
import az.bakuroses.email.EmailService;
import az.bakuroses.meta.MetaCapiService;
import az.bakuroses.orders.OrderRepositories.OrderItemRepository;
import az.bakuroses.orders.OrderRepositories.OrderRepository;
import az.bakuroses.orders.OrderViews.Include;
import az.bakuroses.payments.CheckoutService;
import az.bakuroses.payments.Payment;
import az.bakuroses.payments.Payment.PaymentRepository;
import az.bakuroses.payments.PaymentConfig;
import az.bakuroses.payments.PaymentStatus;
import az.bakuroses.promo.PromoCode;
import az.bakuroses.promo.PromoCode.PromoCodeRepository;
import az.bakuroses.realtime.OrderEvents;
import az.bakuroses.zones.Geo;
import az.bakuroses.zones.Zone;
import az.bakuroses.zones.ZoneController.ZoneRepository;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
  private static final Logger log = LoggerFactory.getLogger(OrderController.class);

  private final OrderRepository orders;
  private final OrderItemRepository orderItems;
  private final ProductRepository products;
  private final ZoneRepository zones;
  private final PromoCodeRepository promos;
  private final PaymentRepository payments;
  private final CheckoutService checkout;
  private final OrderViews views;
  private final OrderEvents events;
  private final EmailService email;
  private final AppEnv env;
  private final TransactionTemplate tx;

  public OrderController(OrderRepository orders, OrderItemRepository orderItems, ProductRepository products,
      ZoneRepository zones, PromoCodeRepository promos, PaymentRepository payments, CheckoutService checkout,
      OrderViews views, OrderEvents events, EmailService email, AppEnv env, TransactionTemplate tx) {
    this.orders = orders;
    this.orderItems = orderItems;
    this.products = products;
    this.zones = zones;
    this.promos = promos;
    this.payments = payments;
    this.checkout = checkout;
    this.views = views;
    this.events = events;
    this.email = email;
    this.env = env;
    this.tx = tx;
  }

  @PostMapping
  Map<String, Object> create(@RequestBody(required = false) JsonNode json, HttpServletRequest req) {
    Body body = Body.of(json);
    String name = body.string("name", true, 1, -1);
    String phone = body.string("phone", true, 6, -1);
    String deliveryFor = body.oneOf("deliveryFor", false, "self", "gift");
    String recipientName = body.string("recipientName", false);
    String recipientPhone = body.string("recipientPhone", false);
    String address = body.string("address", true, 1, -1);
    Double lat = body.number("lat", true);
    Double lng = body.number("lng", true);
    String note = body.string("note", false);
    Instant scheduledDate = body.datetime("scheduledDate", false);
    List<LineItems.Line> items = LineItems.parse(body);

    body.oneOf("paymentType", false, "payriff", "chewick");
    String zoneId = body.string("zoneId", true);
    String promoCode = body.string("promoCode", false);
    String locale = body.oneOf("locale", false, "az", "en", "ru");

    String fbp = body.string("fbp", false, -1, 255);
    String fbc = body.string("fbc", false, -1, 500);

    boolean metaConsent = Boolean.TRUE.equals(body.bool("consent", false));
    if (deliveryFor == null) deliveryFor = "self";
    if (body.valid() && deliveryFor.equals("gift")) {
      if (recipientName == null || recipientName.isBlank()) {
        body.addIssue(List.of("recipientName"), "Recipient name is required");
      }
      if (recipientPhone == null || recipientPhone.strip().length() < 6) {
        body.addIssue(List.of("recipientPhone"), "Recipient phone is required");
      }
    }
    body.throwIfInvalid();

    String lang = locale != null ? locale : "az";
    String paymentType = checkout.currentProvider();

    Zone zone = zones.findById(zoneId).orElse(null);
    if (zone == null || !zone.isActive()) throw ApiException.badRequest("Zone not found");

    if (Geo.haversineKm(lat, lng, zone.getCenterLat(), zone.getCenterLng()) > zone.getRadiusKm()) {
      throw ApiException.badRequest("Selected address is outside the selected delivery zone");
    }

    List<Product> found = products.findActiveByIdIn(LineItems.productIds(items));
    if (found.size() != LineItems.productIds(items).size()) {
      throw ApiException.badRequest("One or more products are unavailable");
    }
    double subtotal = LineItems.subtotal(items, found);

    double discountAmount = 0;
    String promoCodeId = null;
    if (promoCode != null && !promoCode.isEmpty()) {
      PromoCode promo = promos.findByCode(promoCode.toUpperCase().trim()).orElse(null);
      if (promo != null && promo.usableAt(Instant.now())
          && (promo.getMinOrderAmount() == null || subtotal >= promo.getMinOrderAmount())) {
        discountAmount = promo.discountFor(subtotal);
        promoCodeId = promo.getId();
      }
    }

    double deliveryFee = zone.getDeliveryFee();
    double total = Money.round2(subtotal + deliveryFee - discountAmount);

    Order order = new Order();
    order.setCode(OrderCode.generate());
    order.setCustomerName(name);
    order.setCustomerPhone(phone);
    order.setDeliveryFor(deliveryFor);
    order.setRecipientName(deliveryFor.equals("gift") ? recipientName : null);
    order.setRecipientPhone(deliveryFor.equals("gift") ? recipientPhone : null);
    order.setAddress(address);
    order.setLat(lat);
    order.setLng(lng);
    order.setNote(note);
    order.setScheduledDate(scheduledDate);
    order.setTotal(total);
    order.setDeliveryFee(deliveryFee);
    order.setDiscountAmount(discountAmount);
    order.setPromoCodeId(promoCodeId);
    order.setPaymentType(paymentType);
    order.setStatus(OrderStatus.PENDING_PAYMENT);
    order.setZoneId(zoneId);

    order.setMetaConsent(metaConsent);
    if (metaConsent) {
      order.setMetaFbp(fbp);
      order.setMetaFbc(fbc);
      order.setClientIp(MetaCapiService.clientIpOf(req));
      String userAgent = req.getHeader("User-Agent");
      order.setClientUserAgent(userAgent == null ? null : userAgent.substring(0, Math.min(500, userAgent.length())));
    }

    List<CheckoutService.CheckoutItem> checkoutItems = new ArrayList<>();
    tx.executeWithoutResult(status -> {
      orders.saveAndFlush(order);
      for (LineItems.Line line : items) {
        Product product = found.stream().filter(p -> p.getId().equals(line.productId())).findFirst().orElseThrow();
        orderItems.save(new OrderItem(order.getId(), product.getId(), line.quantity(), product.getPrice()));
        checkoutItems.add(new CheckoutService.CheckoutItem(line.quantity(), product.getPrice(), product.getName(),
            product.getImageUrl()));
      }
      orderItems.flush();
    });

    CheckoutService.CheckoutResult result;
    try {
      result = checkout.createCheckout(new CheckoutService.CheckoutOrder(order.getId(), order.getCode(), total,
          deliveryFee, discountAmount, checkoutItems), lang);
    } catch (Exception e) {
      log.error("{} create payment error: {}", paymentType, e.getMessage(), e);
      orders.updateStatus(order.getId(), OrderStatus.CANCELLED, az.bakuroses.common.Times.now());
      throw new ApiException(HttpStatus.BAD_GATEWAY, "Payment gateway error. Please try again.");
    }

    if (result.provider().equals("chewick")) {
      Payment payment = new Payment(order.getId(), total, PaymentStatus.PENDING);
      payment.setLinkId(result.providerOrderId());
      payments.saveAndFlush(payment);
    }

    Map<String, Object> res = new LinkedHashMap<>();
    res.put("orderId", order.getId());
    res.put("paymentUrl", result.paymentUrl());
    return res;
  }

  @GetMapping("/{id}")
  Map<String, Object> get(@PathVariable String id) {
    Order order = orders.findById(id).orElseThrow(() -> ApiException.notFound("Order not found"));
    Map<String, Object> json = views.view(order, Include.ITEMS, Include.ZONE, Include.DELIVERY);

    json.remove("metaFbp");
    json.remove("metaFbc");
    json.remove("clientIp");
    json.remove("clientUserAgent");
    json.remove("metaPurchaseSentAt");
    json.remove("metaConsent");
    json.put("customerPhone", maskPhone(order.getCustomerPhone()));
    return json;
  }

  @GetMapping("/{id}/status")
  Map<String, Object> status(@PathVariable String id) {
    Order order = orders.findById(id).orElseThrow(() -> ApiException.notFound("Order not found"));
    Map<String, Object> json = new LinkedHashMap<>();
    json.put("id", order.getId());
    json.put("status", order.getStatus());
    json.put("updatedAt", order.getUpdatedAt());
    return json;
  }

  static String maskPhone(String phone) {
    return phone.length() <= 4 ? "****" : "*".repeat(Math.max(0, phone.length() - 4)) + phone.substring(phone.length() - 4);
  }

  @AdminOnly
  @PutMapping("/{id}/status")
  Map<String, Object> updateStatus(@PathVariable String id, @RequestBody(required = false) JsonNode json) {
    Body body = Body.of(json);
    String raw = body.oneOf("status", true, names());
    body.throwIfInvalid();
    OrderStatus status = OrderStatus.parse(raw);

    Order current = orders.findById(id).orElseThrow(() -> ApiException.notFound("Order not found"));
    Payment payment = payments.findByOrderId(id).orElse(null);

    if (current.getStatus() == OrderStatus.PENDING_PAYMENT
        && PaymentConfig.ONLINE_PROVIDERS.contains(current.getPaymentType())
        && (payment == null || payment.getStatus() != PaymentStatus.PAID)
        && status != OrderStatus.CANCELLED) {
      throw ApiException.badRequest("Online payment must be paid before confirming this order");
    }

    if (current.getStatus() == status) {
      return views.view(current, Include.PAYMENT);
    }

    current.setStatus(status);
    Order saved = orders.saveAndFlush(current);
    Map<String, Object> view = views.view(saved, Include.ITEMS);

    events.orderStatus(saved.getId(), saved.getStatus().name());
    notifyByStatus(view, saved.getStatus());
    return view;
  }

  private void notifyByStatus(Map<String, Object> order, OrderStatus status) {
    if (status != OrderStatus.CONFIRMED) return;
    email.queue(env.get("ADMIN_EMAIL"), "Yeni Sifariş #" + order.get("code"), "new-order-admin",
        Map.of("order", forTemplate(order)));
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> forTemplate(Map<String, Object> order) {
    Map<String, Object> copy = new LinkedHashMap<>(order);
    copy.put("total", Body.jsNumber((Double) order.get("total")));
    List<Map<String, Object>> items = new ArrayList<>();
    for (Map<String, Object> item : (List<Map<String, Object>>) order.getOrDefault("items", List.of())) {
      Map<String, Object> line = new LinkedHashMap<>(item);
      line.put("price", Body.jsNumber((Double) item.get("price")));
      items.add(line);
    }
    copy.put("items", items);
    return copy;
  }

  @AdminOnly
  @GetMapping
  Map<String, Object> list(@RequestParam(required = false) String page, @RequestParam(required = false) String limit,
      @RequestParam(required = false) String status) {
    int p = page == null ? 1 : Integer.parseInt(page);
    int l = limit == null ? 20 : Integer.parseInt(limit);
    OrderStatus filter = OrderStatus.parse(status);
    PageRequest pageRequest = PageRequest.of(p - 1, l, Sort.by("createdAt").descending());

    Page<Order> result;
    if (filter == OrderStatus.PENDING_PAYMENT) {
      result = Page.empty(pageRequest);
    } else if (filter != null) {
      result = orders.findByStatus(filter, pageRequest);
    } else {
      result = orders.findByStatusNot(OrderStatus.PENDING_PAYMENT, pageRequest);
    }

    Map<String, Object> res = new LinkedHashMap<>();
    res.put("orders", views.views(result.getContent(), Include.ITEMS, Include.ZONE, Include.PAYMENT, Include.PROMO_CODE));
    res.put("total", result.getTotalElements());
    res.put("page", p);
    res.put("limit", l);
    return res;
  }

  private static String[] names() {
    OrderStatus[] values = OrderStatus.values();
    String[] names = new String[values.length];
    for (int i = 0; i < values.length; i++) names[i] = values[i].name();
    return names;
  }
}
