package az.bakuroses.catalog;

import az.bakuroses.common.Ids;
import az.bakuroses.common.Times;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

@Entity
@Table(name = "Product")
public class Product {
  @Id
  private String id;
  private String slug;
  private String name;
  private String subtitle;
  private String stemNote;
  private double price;
  private String imageUrl;
  private String category;
  private String categorySlug;
  private boolean isActive = true;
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

  public Map<String, Object> toJson() {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", id);
    m.put("slug", slug);
    m.put("name", name);
    m.put("subtitle", subtitle);
    m.put("stemNote", stemNote);
    m.put("price", price);
    m.put("imageUrl", imageUrl);
    m.put("category", category);
    m.put("categorySlug", categorySlug);
    m.put("isActive", isActive);
    m.put("createdAt", createdAt);
    m.put("updatedAt", updatedAt);
    return m;
  }

  public String getId() {
    return id;
  }

  public void setId(String id) {
    this.id = id;
  }

  public String getSlug() {
    return slug;
  }

  public void setSlug(String slug) {
    this.slug = slug;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getSubtitle() {
    return subtitle;
  }

  public void setSubtitle(String subtitle) {
    this.subtitle = subtitle;
  }

  public String getStemNote() {
    return stemNote;
  }

  public void setStemNote(String stemNote) {
    this.stemNote = stemNote;
  }

  public double getPrice() {
    return price;
  }

  public void setPrice(double price) {
    this.price = price;
  }

  public String getImageUrl() {
    return imageUrl;
  }

  public void setImageUrl(String imageUrl) {
    this.imageUrl = imageUrl;
  }

  public String getCategory() {
    return category;
  }

  public void setCategory(String category) {
    this.category = category;
  }

  public String getCategorySlug() {
    return categorySlug;
  }

  public void setCategorySlug(String categorySlug) {
    this.categorySlug = categorySlug;
  }

  public boolean isActive() {
    return isActive;
  }

  public void setActive(boolean active) {
    isActive = active;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }
}
