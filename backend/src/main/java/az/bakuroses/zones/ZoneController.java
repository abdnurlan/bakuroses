package az.bakuroses.zones;

import az.bakuroses.admin.AdminOnly;
import az.bakuroses.common.ApiException;
import az.bakuroses.common.Body;
import az.bakuroses.common.Money;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/zones")
public class ZoneController {
  public interface ZoneRepository extends JpaRepository<Zone, String> {
    @Query("select z from Zone z where z.isActive = true order by z.radiusKm asc")
    List<Zone> findActiveBySize();

    @Query("select z from Zone z order by z.radiusKm asc")
    List<Zone> findAllBySize();
  }

  private static final String[] FIELDS = {"name", "centerLat", "centerLng", "radiusKm", "deliveryFee", "color", "isActive"};

  private final ZoneRepository zones;

  public ZoneController(ZoneRepository zones) {
    this.zones = zones;
  }

  @GetMapping
  List<Map<String, Object>> list() {
    return zones.findActiveBySize().stream().map(Zone::toJson).toList();
  }

  @AdminOnly
  @GetMapping("/all")
  List<Map<String, Object>> all() {
    return zones.findAllBySize().stream().map(Zone::toJson).toList();
  }

  @PostMapping("/check-coverage")
  Map<String, Object> checkCoverage(@RequestBody(required = false) JsonNode body) {
    JsonNode lat = body == null ? null : body.get("lat");
    JsonNode lng = body == null ? null : body.get("lng");
    if (lat == null || lng == null || !lat.isNumber() || !lng.isNumber()) {
      throw ApiException.badRequest("lat and lng are required numbers");
    }
    double la = lat.asDouble();
    double ln = lng.asDouble();

    Zone matched = zones.findActiveBySize().stream()
        .filter(z -> Geo.haversineKm(la, ln, z.getCenterLat(), z.getCenterLng()) <= z.getRadiusKm())
        .findFirst()
        .orElse(null);

    Map<String, Object> res = new LinkedHashMap<>();
    if (matched == null) {
      res.put("covered", false);
      res.put("zone", null);
      res.put("distanceKm", null);
      res.put("deliveryFee", null);
      return res;
    }

    double distance = Geo.haversineKm(la, ln, matched.getCenterLat(), matched.getCenterLng());
    res.put("covered", true);
    res.put("zone", matched.toJson());
    res.put("distanceKm", Money.round2(distance));
    res.put("deliveryFee", matched.getDeliveryFee());
    return res;
  }

  @AdminOnly
  @PostMapping
  ResponseEntity<Map<String, Object>> create(@RequestBody(required = false) JsonNode json) {
    Body body = Body.of(json);
    Zone z = new Zone();
    z.setName(body.string("name", true, 1, -1));
    Double centerLat = body.number("centerLat", true);
    Double centerLng = body.number("centerLng", true);
    Double radiusKm = body.positive("radiusKm", true);
    Double deliveryFee = body.min("deliveryFee", false, 0);
    z.setColor(body.string("color", false));
    Boolean active = body.bool("isActive", false);
    body.throwIfInvalid();

    z.setCenterLat(centerLat);
    z.setCenterLng(centerLng);
    z.setRadiusKm(radiusKm);
    if (deliveryFee != null) z.setDeliveryFee(deliveryFee);
    if (active != null) z.setActive(active);
    return ResponseEntity.status(HttpStatus.CREATED).body(zones.saveAndFlush(z).toJson());
  }

  @AdminOnly
  @PutMapping("/{id}")
  @Transactional
  public Map<String, Object> update(@PathVariable String id, @RequestBody(required = false) JsonNode json) {
    Body body = Body.of(json);
    String name = body.string("name", false, 1, -1);
    Double centerLat = body.number("centerLat", false);
    Double centerLng = body.number("centerLng", false);
    Double radiusKm = body.positive("radiusKm", false);
    Double deliveryFee = body.min("deliveryFee", false, 0);
    String color = body.string("color", false);
    Boolean active = body.bool("isActive", false);
    body.requireAnyOf(FIELDS);
    body.throwIfInvalid();

    Zone z = zones.findById(id).orElseThrow(() -> new IllegalStateException("Zone " + id + " not found"));
    if (name != null) z.setName(name);
    if (centerLat != null) z.setCenterLat(centerLat);
    if (centerLng != null) z.setCenterLng(centerLng);
    if (radiusKm != null) z.setRadiusKm(radiusKm);
    if (deliveryFee != null) z.setDeliveryFee(deliveryFee);
    if (color != null) z.setColor(color);
    if (active != null) z.setActive(active);
    return zones.saveAndFlush(z).toJson();
  }

  @AdminOnly
  @DeleteMapping("/{id}")
  @Transactional
  public Map<String, Object> delete(@PathVariable String id) {
    Zone z = zones.findById(id).orElseThrow(() -> new IllegalStateException("Zone " + id + " not found"));
    z.setActive(false);
    zones.saveAndFlush(z);
    return Map.of("ok", true);
  }
}
