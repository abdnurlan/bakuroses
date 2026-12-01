package az.bakuroses.orders;

public enum OrderStatus {
  PENDING_PAYMENT,
  CONFIRMED,
  PREPARING,
  ON_THE_WAY,
  DELIVERED,
  CANCELLED;

  public static OrderStatus parse(String value) {
    for (OrderStatus s : values()) {
      if (s.name().equals(value)) return s;
    }
    return null;
  }
}
