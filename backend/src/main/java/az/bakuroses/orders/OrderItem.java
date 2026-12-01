package az.bakuroses.orders;

import az.bakuroses.common.Ids;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.LinkedHashMap;
import java.util.Map;

@Entity
@Table(name = "OrderItem")
public class OrderItem {
  @Id
  private String id;
  private String orderId;
  private String productId;
  private int quantity;
  private double price;

  protected OrderItem() {
  }

  public OrderItem(String orderId, String productId, int quantity, double price) {
    this.orderId = orderId;
    this.productId = productId;
    this.quantity = quantity;
    this.price = price;
  }

  @PrePersist
  void onCreate() {
    if (id == null) id = Ids.cuid();
  }

  public Map<String, Object> toJson() {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", id);
    m.put("orderId", orderId);
    m.put("productId", productId);
    m.put("quantity", quantity);
    m.put("price", price);
    return m;
  }

  public String getOrderId() {
    return orderId;
  }

  public String getProductId() {
    return productId;
  }

  public int getQuantity() {
    return quantity;
  }

  public double getPrice() {
    return price;
  }
}
