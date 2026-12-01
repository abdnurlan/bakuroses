package az.bakuroses.payments;

import az.bakuroses.common.Ids;
import az.bakuroses.common.Times;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.type.PostgreSQLEnumJdbcType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

@Entity
@Table(name = "Payment")
public class Payment {
  public interface PaymentRepository extends JpaRepository<Payment, String> {
    Optional<Payment> findByOrderId(String orderId);

    List<Payment> findByOrderIdIn(Collection<String> orderIds);

    @Query("select p from Payment p where p.linkId in :ids or p.transactionId in :ids order by p.createdAt asc")
    List<Payment> findByLinkOrTransactionId(Collection<String> ids);
  }

  @Id
  private String id;
  private String orderId;
  private double amount;
  private String currency = "AZN";
  @Enumerated(EnumType.STRING)
  @JdbcType(PostgreSQLEnumJdbcType.class)
  private PaymentStatus status = PaymentStatus.PENDING;
  private String linkId;
  private String transactionId;
  private Instant createdAt;

  protected Payment() {
  }

  public Payment(String orderId, double amount, PaymentStatus status) {
    this.orderId = orderId;
    this.amount = amount;
    this.status = status;
  }

  @PrePersist
  void onCreate() {
    if (id == null) id = Ids.cuid();
    if (createdAt == null) createdAt = Times.now();
  }

  public Map<String, Object> toJson() {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", id);
    m.put("orderId", orderId);
    m.put("amount", amount);
    m.put("currency", currency);
    m.put("status", status);
    m.put("linkId", linkId);
    m.put("transactionId", transactionId);
    m.put("createdAt", createdAt);
    return m;
  }

  public String getOrderId() {
    return orderId;
  }

  public PaymentStatus getStatus() {
    return status;
  }

  public void setStatus(PaymentStatus status) {
    this.status = status;
  }

  public String getLinkId() {
    return linkId;
  }

  public void setLinkId(String linkId) {
    this.linkId = linkId;
  }

  public String getTransactionId() {
    return transactionId;
  }

  public void setTransactionId(String transactionId) {
    this.transactionId = transactionId;
  }
}
