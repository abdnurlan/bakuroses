package az.bakuroses.orders;

import az.bakuroses.common.Ids;
import az.bakuroses.common.Times;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.hibernate.annotations.JdbcType;
import org.hibernate.dialect.type.PostgreSQLEnumJdbcType;

@Entity(name = "CustomerOrder")
@Table(name = "Order")
public class Order {
  @Id
  private String id;
  private String code;
  private String customerName;
  private String customerPhone;
  private String deliveryFor = "self";
  private String recipientName;
  private String recipientPhone;
  private String address;
  private double lat;
  private double lng;
  private String note;
  private Instant scheduledDate;
  private double total;
  private String paymentType;
  @Enumerated(EnumType.STRING)
  @JdbcType(PostgreSQLEnumJdbcType.class)
  private OrderStatus status = OrderStatus.PENDING_PAYMENT;
  private String zoneId;
  private Instant createdAt;
  private Instant updatedAt;
  private double discountAmount;
  private String promoCodeId;
  private double deliveryFee;

  private String metaFbp;
  private String metaFbc;
  private String clientIp;
  private String clientUserAgent;
  private Instant metaPurchaseSentAt;

  private boolean metaConsent;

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

  public Map<String, Object> toJson() {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", id);
    m.put("code", code);
    m.put("customerName", customerName);
    m.put("customerPhone", customerPhone);
    m.put("deliveryFor", deliveryFor);
    m.put("recipientName", recipientName);
    m.put("recipientPhone", recipientPhone);
    m.put("address", address);
    m.put("lat", lat);
    m.put("lng", lng);
    m.put("note", note);
    m.put("scheduledDate", scheduledDate);
    m.put("total", total);
    m.put("paymentType", paymentType);
    m.put("status", status);
    m.put("zoneId", zoneId);
    m.put("createdAt", createdAt);
    m.put("updatedAt", updatedAt);
    m.put("discountAmount", discountAmount);
    m.put("promoCodeId", promoCodeId);
    m.put("deliveryFee", deliveryFee);
    m.put("metaFbp", metaFbp);
    m.put("metaFbc", metaFbc);
    m.put("clientIp", clientIp);
    m.put("clientUserAgent", clientUserAgent);
    m.put("metaPurchaseSentAt", metaPurchaseSentAt);
    m.put("metaConsent", metaConsent);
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

  public String getCustomerName() {
    return customerName;
  }

  public void setCustomerName(String customerName) {
    this.customerName = customerName;
  }

  public String getCustomerPhone() {
    return customerPhone;
  }

  public void setCustomerPhone(String customerPhone) {
    this.customerPhone = customerPhone;
  }

  public void setDeliveryFor(String deliveryFor) {
    this.deliveryFor = deliveryFor;
  }

  public void setRecipientName(String recipientName) {
    this.recipientName = recipientName;
  }

  public void setRecipientPhone(String recipientPhone) {
    this.recipientPhone = recipientPhone;
  }

  public String getAddress() {
    return address;
  }

  public void setAddress(String address) {
    this.address = address;
  }

  public void setLat(double lat) {
    this.lat = lat;
  }

  public void setLng(double lng) {
    this.lng = lng;
  }

  public String getNote() {
    return note;
  }

  public void setNote(String note) {
    this.note = note;
  }

  public void setScheduledDate(Instant scheduledDate) {
    this.scheduledDate = scheduledDate;
  }

  public double getTotal() {
    return total;
  }

  public void setTotal(double total) {
    this.total = total;
  }

  public String getPaymentType() {
    return paymentType;
  }

  public void setPaymentType(String paymentType) {
    this.paymentType = paymentType;
  }

  public OrderStatus getStatus() {
    return status;
  }

  public void setStatus(OrderStatus status) {
    this.status = status;
  }

  public String getZoneId() {
    return zoneId;
  }

  public void setZoneId(String zoneId) {
    this.zoneId = zoneId;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public Instant getUpdatedAt() {
    return updatedAt;
  }

  public double getDiscountAmount() {
    return discountAmount;
  }

  public void setDiscountAmount(double discountAmount) {
    this.discountAmount = discountAmount;
  }

  public String getPromoCodeId() {
    return promoCodeId;
  }

  public void setPromoCodeId(String promoCodeId) {
    this.promoCodeId = promoCodeId;
  }

  public double getDeliveryFee() {
    return deliveryFee;
  }

  public void setDeliveryFee(double deliveryFee) {
    this.deliveryFee = deliveryFee;
  }

  public String getMetaFbp() {
    return metaFbp;
  }

  public void setMetaFbp(String metaFbp) {
    this.metaFbp = metaFbp;
  }

  public String getMetaFbc() {
    return metaFbc;
  }

  public void setMetaFbc(String metaFbc) {
    this.metaFbc = metaFbc;
  }

  public String getClientIp() {
    return clientIp;
  }

  public void setClientIp(String clientIp) {
    this.clientIp = clientIp;
  }

  public String getClientUserAgent() {
    return clientUserAgent;
  }

  public void setClientUserAgent(String clientUserAgent) {
    this.clientUserAgent = clientUserAgent;
  }

  public boolean isMetaConsent() {
    return metaConsent;
  }

  public void setMetaConsent(boolean metaConsent) {
    this.metaConsent = metaConsent;
  }
}
