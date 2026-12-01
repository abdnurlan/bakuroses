package az.bakuroses.payments;

import az.bakuroses.common.AppEnv;
import az.bakuroses.common.Money;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class CheckoutService {
  private static final Logger log = LoggerFactory.getLogger(CheckoutService.class);

  public record CheckoutItem(int quantity, double price, String productName, String productImageUrl) {
  }

  public record CheckoutOrder(String id, String code, double total, double deliveryFee, double discountAmount,
      List<CheckoutItem> items) {
  }

  public record CheckoutResult(String provider, String providerOrderId, String paymentUrl) {
  }

  private final PaymentConfig config;
  private final AppEnv env;
  private final PayriffClient payriff;
  private final ChewickClient chewick;

  public CheckoutService(PaymentConfig config, AppEnv env, PayriffClient payriff, ChewickClient chewick) {
    this.config = config;
    this.env = env;
    this.payriff = payriff;
    this.chewick = chewick;
  }

  public String currentProvider() {
    return config.activeProvider();
  }

  public CheckoutResult createCheckout(CheckoutOrder order, String lang) throws Exception {
    String provider = config.activeProvider();
    String apiUrl = String.valueOf(env.get("API_URL"));
    String clientUrl = String.valueOf(env.get("CLIENT_URL"));

    if ("1".equals(env.get("PAYMENT_TEST_BYPASS"))
        && env.get("CLIENT_URL", "").matches("^http://localhost(:\\d+)?$")) {
      log.info("🧪 PAYMENT_TEST_BYPASS: order {} ({} AZN) skips the gateway", order.code(), order.total());
      return new CheckoutResult(provider, "test-" + order.id(), apiUrl + "/payments/callback?locale=" + lang);
    }

    if (provider.equals("chewick")) {
      ChewickClient.PaymentLink link = chewick.createPaymentLink("Baku Roses #" + order.code(), chewickItems(order));
      return new CheckoutResult(provider, link.id(), link.paymentUrl());
    }

    PayriffClient.CreatedOrder created = payriff.createOrder(new PayriffClient.CreateOrder(
        order.id(),
        order.total(),
        "AZN",
        "Sifariş #" + order.code(),
        apiUrl + "/payments/callback?locale=" + lang,
        clientUrl + "/" + lang + "/success",
        clientUrl + "/" + lang + "/error",
        clientUrl + "/" + lang + "/error",
        lang.toUpperCase(Locale.ROOT)));
    return new CheckoutResult(provider, created.payriffOrderId(), created.paymentUrl());
  }

  List<ChewickClient.LineItem> chewickItems(CheckoutOrder order) {
    long totalQapik = Money.toQapik(order.total());
    List<ChewickClient.LineItem> aggregate =
        List.of(new ChewickClient.LineItem("Sifariş #" + order.code(), totalQapik, 1, null));

    if (order.discountAmount() > 0) return aggregate;

    List<ChewickClient.LineItem> items = new ArrayList<>();
    for (CheckoutItem item : order.items()) {
      items.add(new ChewickClient.LineItem(item.productName(), Money.toQapik(item.price()), item.quantity(),
          absoluteImageUrl(item.productImageUrl())));
    }
    if (order.deliveryFee() > 0) {
      items.add(new ChewickClient.LineItem("Çatdırılma", Money.toQapik(order.deliveryFee()), 1, null));
    }

    long sum = items.stream().mapToLong(i -> i.amount() * i.quantity()).sum();
    if (sum != totalQapik || items.stream().anyMatch(i -> i.amount() < 1)) {
      log.warn("Chewick line items ({} qəpik) do not match order {} total ({} qəpik) — sending a single line.",
          sum, order.code(), totalQapik);
      return aggregate;
    }
    return items;
  }

  String absoluteImageUrl(String imageUrl) {
    if (imageUrl == null || imageUrl.isEmpty()) return null;
    if (imageUrl.matches("(?i)^https?://.*")) return imageUrl;

    String apiUrl = env.get("API_URL");
    if (apiUrl == null || apiUrl.isEmpty()) return null;
    try {
      URI api = URI.create(apiUrl);
      URI origin = new URI(api.getScheme(), null, api.getHost(), api.getPort(), "/", null, null);
      return origin.resolve(imageUrl).toString();
    } catch (Exception e) {
      return null;
    }
  }
}
