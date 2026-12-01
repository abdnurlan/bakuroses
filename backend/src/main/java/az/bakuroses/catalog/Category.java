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
@Table(name = "Category")
public class Category {
  @Id
  private String id;
  private String slug;
  private String name;
  private String description;
  private String imageUrl;
  private int sortOrder;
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
    m.put("description", description);
    m.put("imageUrl", imageUrl);
    m.put("sortOrder", sortOrder);
    m.put("isActive", isActive);
    m.put("createdAt", createdAt);
    m.put("updatedAt", updatedAt);
    return m;
  }

  public String getId() {
    return id;
  }

  public String getSlug() {
    return slug;
  }

  public void setSlug(String slug) {
    this.slug = slug;
  }

  public void setName(String name) {
    this.name = name;
  }

  public void setDescription(String description) {
    this.description = description;
  }

  public void setImageUrl(String imageUrl) {
    this.imageUrl = imageUrl;
  }

  public void setSortOrder(int sortOrder) {
    this.sortOrder = sortOrder;
  }

  public void setActive(boolean active) {
    isActive = active;
  }
}
