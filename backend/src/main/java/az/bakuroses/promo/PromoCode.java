package az.bakuroses.promo;

import az.bakuroses.common.Ids;
import az.bakuroses.common.Money;
import az.bakuroses.common.Times;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

@Entity
@Table(name = "PromoCode")
public class PromoCode {
  public interface PromoCodeRepository extends JpaRepository<PromoCode, String> {
    Optional<PromoCode> findByCode(String code);

    List<PromoCode> findAllByOrderByCreatedAtDesc();

    @Modifying
    @Transactional
    @Query("update PromoCode p set p.usedCount = p.usedCount + 1, p.updatedAt = :at where p.id = :id")
    int incrementUsed(String id, Instant at);
  }

  @Id
  private String id;
  private String code;

  private String discountType;
  private double discountValue;
  private Double minOrderAmount;
  private Integer maxUses;
  private int usedCount;
  private boolean isActive = true;
  private Instant expiresAt;
  private Instant createdAt;
  private Instant updatedAt;

  @PrePersist
  void onCreate() {
    if (id == null) id = Ids.cuid();
    if (createdAt == null) createdAt = Times.now();
    updatedAt = Times.now();
  }

  @PreUpdate
  void onUpdate() {
    updatedAt = Times.now();
  }

  public boolean usableAt(Instant now) {
    return isActive && (expiresAt == null || expiresAt.isAfter(now)) && (maxUses == null || usedCount < maxUses);
  }

  public double rawDiscountFor(double subtotal) {
    return "percent".equals(discountType)
        ? Math.min((subtotal * discountValue) / 100, subtotal)
        : Math.min(discountValue, subtotal);
  }

  public double discountFor(double subtotal) {
    return Money.round2(rawDiscountFor(subtotal));
  }

  public Map<String, Object> toJson() {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", id);
    m.put("code", code);
    m.put("discountType", discountType);
    m.put("discountValue", discountValue);
    m.put("minOrderAmount", minOrderAmount);
    m.put("maxUses", maxUses);
    m.put("usedCount", usedCount);
    m.put("isActive", isActive);
    m.put("expiresAt", expiresAt);
    m.put("createdAt", createdAt);
    m.put("updatedAt", updatedAt);
    return m;
  }

  public String getId() {
    return id;
  }

  public String getCode() {
    return code;
  }

  public void setCode(String code) {
    this.code = code;
  }

  public String getDiscountType() {
    return discountType;
  }

  public void setDiscountType(String discountType) {
    this.discountType = discountType;
  }

  public double getDiscountValue() {
    return discountValue;
  }

  public void setDiscountValue(double discountValue) {
    this.discountValue = discountValue;
  }

  public Double getMinOrderAmount() {
    return minOrderAmount;
  }

  public void setMinOrderAmount(Double minOrderAmount) {
    this.minOrderAmount = minOrderAmount;
  }

  public Integer getMaxUses() {
    return maxUses;
  }

  public void setMaxUses(Integer maxUses) {
    this.maxUses = maxUses;
  }

  public int getUsedCount() {
    return usedCount;
  }

  public boolean isActive() {
    return isActive;
  }

  public void setActive(boolean active) {
    isActive = active;
  }

  public Instant getExpiresAt() {
    return expiresAt;
  }

  public void setExpiresAt(Instant expiresAt) {
    this.expiresAt = expiresAt;
  }
}
