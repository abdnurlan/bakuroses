package az.bakuroses.orders;

import az.bakuroses.catalog.CatalogRepositories.ProductRepository;
import az.bakuroses.catalog.Product;
import az.bakuroses.delivery.Delivery;
import az.bakuroses.delivery.Delivery.DeliveryRepository;
import az.bakuroses.orders.OrderRepositories.OrderItemRepository;
import az.bakuroses.payments.Payment;
import az.bakuroses.payments.Payment.PaymentRepository;
import az.bakuroses.promo.PromoCode;
import az.bakuroses.promo.PromoCode.PromoCodeRepository;
import az.bakuroses.zones.Zone;
import az.bakuroses.zones.ZoneController.ZoneRepository;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class OrderViews {
  public enum Include {
    ITEMS("items"), ZONE("zone"), DELIVERY("delivery"), PAYMENT("payment"), PROMO_CODE("promoCode");

    final String key;

    Include(String key) {
      this.key = key;
    }
  }

  private final OrderItemRepository items;
  private final ProductRepository products;
  private final ZoneRepository zones;
  private final DeliveryRepository deliveries;
  private final PaymentRepository payments;
  private final PromoCodeRepository promos;

  public OrderViews(OrderItemRepository items, ProductRepository products, ZoneRepository zones,
      DeliveryRepository deliveries, PaymentRepository payments, PromoCodeRepository promos) {
    this.items = items;
    this.products = products;
    this.zones = zones;
    this.deliveries = deliveries;
    this.payments = payments;
    this.promos = promos;
  }

  public Map<String, Object> view(Order order, Include... include) {
    return views(List.of(order), include).getFirst();
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> views(List<Order> orders, Include... include) {
    List<String> ids = orders.stream().map(Order::getId).toList();
    List<Map<String, Object>> out = new ArrayList<>();

    Map<String, List<Map<String, Object>>> itemsByOrder = null;
    Map<String, Zone> zoneById = null;
    Map<String, Delivery> deliveryByOrder = null;
    Map<String, Payment> paymentByOrder = null;
    Map<String, PromoCode> promoById = null;

    for (Include inc : include) {
      switch (inc) {
        case ITEMS -> itemsByOrder = itemsWithProducts(ids);
        case ZONE -> zoneById = byKey(zones.findAllById(distinct(orders.stream().map(Order::getZoneId).toList())),
            Zone::getId);
        case DELIVERY -> deliveryByOrder = byKey(deliveries.findByOrderIdIn(ids), Delivery::getOrderId);
        case PAYMENT -> paymentByOrder = byKey(payments.findByOrderIdIn(ids), Payment::getOrderId);
        case PROMO_CODE -> promoById = byKey(promos.findAllById(
            distinct(orders.stream().map(Order::getPromoCodeId).filter(Objects::nonNull).toList())), PromoCode::getId);
      }
    }

    for (Order o : orders) {
      Map<String, Object> json = o.toJson();
      for (Include inc : include) {
        switch (inc) {
          case ITEMS -> json.put(inc.key, itemsByOrder.getOrDefault(o.getId(), List.of()));
          case ZONE -> json.put(inc.key, toJson(zoneById.get(o.getZoneId()), Zone::toJson));
          case DELIVERY -> json.put(inc.key, toJson(deliveryByOrder.get(o.getId()), Delivery::toJson));
          case PAYMENT -> json.put(inc.key, toJson(paymentByOrder.get(o.getId()), Payment::toJson));
          case PROMO_CODE -> json.put(inc.key,
              o.getPromoCodeId() == null ? null : toJson(promoById.get(o.getPromoCodeId()), PromoCode::toJson));
        }
      }
      out.add(json);
    }
    return out;
  }

  private Map<String, List<Map<String, Object>>> itemsWithProducts(Collection<String> orderIds) {
    List<OrderItem> all = items.findByOrderIdIn(orderIds);
    Map<String, Product> productById = byKey(
        products.findAllById(distinct(all.stream().map(OrderItem::getProductId).toList())), Product::getId);

    return all.stream().collect(Collectors.groupingBy(OrderItem::getOrderId, Collectors.mapping(item -> {
      Map<String, Object> json = item.toJson();
      json.put("product", toJson(productById.get(item.getProductId()), Product::toJson));
      return json;
    }, Collectors.toList())));
  }

  private static <T> Map<String, Object> toJson(T row, Function<T, Map<String, Object>> mapper) {
    return row == null ? null : mapper.apply(row);
  }

  private static <T> Map<String, T> byKey(List<T> rows, Function<T, String> key) {
    return rows.stream().collect(Collectors.toMap(key, Function.identity(), (a, b) -> a));
  }

  private static List<String> distinct(List<String> ids) {
    return ids.stream().distinct().toList();
  }
}
