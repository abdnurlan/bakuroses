package az.bakuroses.realtime;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class OrderEvents {
  private final OrderSocketHandler socket;

  public OrderEvents(OrderSocketHandler socket) {
    this.socket = socket;
  }

  public void orderStatus(String orderId, String status) {
    socket.emit("order:" + orderId, "status-change", Map.of("status", status));
  }

  public void courierLocation(String orderId, double lat, double lng, double heading) {
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("lat", lat);
    payload.put("lng", lng);
    payload.put("heading", heading);
    socket.emit("order:" + orderId, "courier-location", payload);
  }
}
