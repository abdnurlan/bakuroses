package az.bakuroses.zones;

import az.bakuroses.common.Ids;
import az.bakuroses.common.Times;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Entity
@Table(name = "Zone")
public class Zone {
  @Id
  private String id;
  private String name;
  private double centerLat;
  private double centerLng;
  private double radiusKm;
  private double deliveryFee;
  private String color;
  private boolean isActive = true;
  private Instant createdAt;

  @PrePersist
  void onCreate() {
    if (id == null) id = Ids.cuid();
    if (createdAt == null) createdAt = Times.now();
  }

  public Map<String, Object> toJson() {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", id);
    m.put("name", name);
    m.put("centerLat", centerLat);
    m.put("centerLng", centerLng);
    m.put("radiusKm", radiusKm);
    m.put("deliveryFee", deliveryFee);
    m.put("color", color);
    m.put("isActive", isActive);
    m.put("createdAt", createdAt);
    return m;
  }

  public String getId() {
    return id;
  }

  public void setName(String name) {
    this.name = name;
  }

  public double getCenterLat() {
    return centerLat;
  }

  public void setCenterLat(double centerLat) {
    this.centerLat = centerLat;
  }

  public double getCenterLng() {
    return centerLng;
  }

  public void setCenterLng(double centerLng) {
    this.centerLng = centerLng;
  }

  public double getRadiusKm() {
    return radiusKm;
  }

  public void setRadiusKm(double radiusKm) {
    this.radiusKm = radiusKm;
  }

  public double getDeliveryFee() {
    return deliveryFee;
  }

  public void setDeliveryFee(double deliveryFee) {
    this.deliveryFee = deliveryFee;
  }

  public void setColor(String color) {
    this.color = color;
  }

  public boolean isActive() {
    return isActive;
  }

  public void setActive(boolean active) {
    isActive = active;
  }
}
