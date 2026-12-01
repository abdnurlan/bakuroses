package az.bakuroses.payments;

import static org.assertj.core.api.Assertions.assertThat;

import az.bakuroses.common.AppEnv;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class CheckoutServiceTest {
  private final CheckoutService checkout = new CheckoutService(null,
      new AppEnv(new MockEnvironment().withProperty("API_URL", "https://api.bakuroses.az/api")), null, null);

  private static CheckoutService.CheckoutOrder order(double total, double fee, double discount) {
    return new CheckoutService.CheckoutOrder("o1", "BR-X-1", total, fee, discount, List.of(
        new CheckoutService.CheckoutItem(2, 89, "Qırmızı Gül", "/uploads/products/a.jpg"),
        new CheckoutService.CheckoutItem(1, 55, "Yasəmən", "https://cdn.example/b.jpg")));
  }

  @Test
  void itemisesLinesAndDeliveryInQapik() {
    var items = checkout.chewickItems(order(238, 5, 0));
    assertThat(items).containsExactly(
        new ChewickClient.LineItem("Qırmızı Gül", 8900, 2, "https://api.bakuroses.az/uploads/products/a.jpg"),
        new ChewickClient.LineItem("Yasəmən", 5500, 1, "https://cdn.example/b.jpg"),
        new ChewickClient.LineItem("Çatdırılma", 500, 1, null));
  }

  @Test
  void collapsesADiscountedOrderToOneLine() {
    assertThat(checkout.chewickItems(order(214.7, 5, 23.3)))
        .containsExactly(new ChewickClient.LineItem("Sifariş #BR-X-1", 21470, 1, null));
  }

  @Test
  void collapsesWhenLinesDoNotAddUp() {
    assertThat(checkout.chewickItems(order(240, 5, 0)))
        .containsExactly(new ChewickClient.LineItem("Sifariş #BR-X-1", 24000, 1, null));
  }

  @Test
  void parsesPositiveIntegersLikeNumber() {
    assertThat(PaymentConfig.positiveInt("30", 1)).isEqualTo(30);
    assertThat(PaymentConfig.positiveInt("1.9", 5)).isEqualTo(1);
    assertThat(PaymentConfig.positiveInt("", 5)).isEqualTo(5);
    assertThat(PaymentConfig.positiveInt("-2", 5)).isEqualTo(5);
    assertThat(PaymentConfig.positiveInt("abc", 5)).isEqualTo(5);
  }

  @Test
  void findsChewickIdsInCallbacks() throws Exception {
    var json = tools.jackson.databind.json.JsonMapper.builder().build();
    assertThat(PaymentController.extractChewickIds(json.readTree("{\"data\":{\"linkId\":\" l1 \"},\"transactionId\":\"t1\"}")))
        .isEqualTo(new PaymentController.ChewickIds("l1", "t1"));
    assertThat(PaymentController.extractChewickIds(json.readTree("{\"linkId\":\"\",\"order\":\"x\"}")))
        .isEqualTo(new PaymentController.ChewickIds(null, null));
  }
}
