package az.bakuroses.delivery;

import az.bakuroses.admin.AdminOnly;
import az.bakuroses.common.ApiException;
import az.bakuroses.common.Body;
import az.bakuroses.delivery.Delivery.DeliveryRepository;
import az.bakuroses.orders.Order;
import az.bakuroses.orders.OrderRepositories.OrderRepository;
import az.bakuroses.realtime.OrderEvents;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/deliveries")
@AdminOnly
public class DeliveryController {
  private final DeliveryRepository deliveries;
  private final OrderRepository orders;
  private final OrderEvents events;

  public DeliveryController(DeliveryRepository deliveries, OrderRepository orders, OrderEvents events) {
    this.deliveries = deliveries;
    this.orders = orders;
    this.events = events;
  }

  @PostMapping("/{id}/location")
  @Transactional
  public Map<String, Object> location(@PathVariable String id, @RequestBody(required = false) JsonNode json) {
    Body body = Body.of(json);
    Double lat = body.number("lat", true);
    Double lng = body.number("lng", true);
    Double heading = body.number("heading", false);
    if (heading != null && (heading < 0 || heading > 360)) {
      body.addIssue(List.of("heading"), "Number must be between 0 and 360");
    }
    body.throwIfInvalid();
    double h = heading == null ? 0 : heading;

    Delivery delivery = deliveries.findById(id).orElseThrow(() -> new IllegalStateException("Delivery " + id + " not found"));
    delivery.moveTo(lat, lng, h);
    deliveries.saveAndFlush(delivery);

    events.courierLocation(delivery.getOrderId(), lat, lng, h);
    return Map.of("ok", true);
  }

  @PostMapping("/order/{orderId}")
  @Transactional
  public ResponseEntity<Map<String, Object>> start(@PathVariable String orderId) {
    Delivery delivery = deliveries.findByOrderId(orderId)
        .orElseGet(() -> deliveries.saveAndFlush(new Delivery(orderId)));
    return ResponseEntity.status(HttpStatus.CREATED).body(delivery.toJson());
  }

  @GetMapping
  @Transactional(readOnly = true)
  public List<Map<String, Object>> list() {
    List<Delivery> all = deliveries.findAll();
    Map<String, Order> byId = orders.findAllById(all.stream().map(Delivery::getOrderId).toList()).stream()
        .collect(Collectors.toMap(Order::getId, Function.identity()));
    return all.stream().map(d -> withOrder(d, byId.get(d.getOrderId()))).toList();
  }

  @GetMapping("/{id}")
  @Transactional(readOnly = true)
  public Map<String, Object> get(@PathVariable String id) {
    Delivery d = deliveries.findById(id).orElseThrow(() -> ApiException.notFound("Delivery not found"));
    return withOrder(d, orders.findById(d.getOrderId()).orElse(null));
  }

  private static Map<String, Object> withOrder(Delivery d, Order order) {
    Map<String, Object> json = d.toJson();
    json.put("order", order == null ? null : order.toJson());
    return json;
  }
}
