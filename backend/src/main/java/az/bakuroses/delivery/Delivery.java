package az.bakuroses.delivery;

import az.bakuroses.common.Ids;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

@Entity
@Table(name = "Delivery")
public class Delivery {
  public interface DeliveryRepository extends JpaRepository<Delivery, String> {
    Optional<Delivery> findByOrderId(String orderId);

    List<Delivery> findByOrderIdIn(Collection<String> orderIds);
  }

  @Id
  private String id;
  private String orderId;
  private Double currentLat;
  private Double currentLng;
  private Double heading;

  protected Delivery() {
  }

  public Delivery(String orderId) {
    this.orderId = orderId;
  }

  @PrePersist
  void onCreate() {
    if (id == null) id = Ids.cuid();
  }

  public Map<String, Object> toJson() {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", id);
    m.put("orderId", orderId);
    m.put("currentLat", currentLat);
    m.put("currentLng", currentLng);
    m.put("heading", heading);
    return m;
  }

  public String getOrderId() {
    return orderId;
  }

  public void moveTo(double lat, double lng, double heading) {
    this.currentLat = lat;
    this.currentLng = lng;
    this.heading = heading;
  }
}
