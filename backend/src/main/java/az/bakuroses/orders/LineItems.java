package az.bakuroses.orders;

import az.bakuroses.catalog.Product;
import az.bakuroses.common.Body;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import tools.jackson.databind.JsonNode;

public final class LineItems {
  public record Line(String productId, int quantity) {
  }

  private LineItems() {
  }

  public static List<Line> parse(Body body) {
    List<Line> lines = new ArrayList<>();
    if (!body.has("items")) {
      body.addIssue(List.of("items"), "Required");
      return lines;
    }
    JsonNode items = body.node().get("items");
    if (!items.isArray()) {
      body.addIssue(List.of("items"), "Expected array");
      return lines;
    }
    if (items.isEmpty()) {
      body.addIssue(List.of("items"), "Array must contain at least 1 element(s)");
      return lines;
    }

    for (int i = 0; i < items.size(); i++) {
      JsonNode item = items.get(i);
      JsonNode productId = item.isObject() ? item.get("productId") : null;
      JsonNode quantity = item.isObject() ? item.get("quantity") : null;
      boolean ok = true;
      if (productId == null || !productId.isString()) {
        body.addIssue(List.of("items", i, "productId"), "Expected string");
        ok = false;
      }
      if (quantity == null || !quantity.isNumber() || quantity.asDouble() != Math.rint(quantity.asDouble())
          || quantity.asDouble() <= 0) {
        body.addIssue(List.of("items", i, "quantity"), "Expected positive integer");
        ok = false;
      }
      if (ok) lines.add(new Line(productId.asString(), (int) quantity.asDouble()));
    }
    return lines;
  }

  public static Set<String> productIds(List<Line> lines) {
    Set<String> ids = new LinkedHashSet<>();
    for (Line l : lines) ids.add(l.productId());
    return ids;
  }

  public static double subtotal(List<Line> lines, List<Product> products) {
    double sum = 0;
    for (Line l : lines) {
      double price = products.stream().filter(p -> p.getId().equals(l.productId()))
          .mapToDouble(Product::getPrice).findFirst().orElse(0);
      sum += price * l.quantity();
    }
    return sum;
  }
}
