package az.bakuroses.catalog;

import az.bakuroses.admin.AdminOnly;
import az.bakuroses.catalog.CatalogRepositories.CategoryRepository;
import az.bakuroses.common.ApiException;
import az.bakuroses.common.Body;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/categories")
public class CategoryController {
  private static final String[] FIELDS = {"slug", "name", "description", "imageUrl", "sortOrder", "isActive"};

  private final CategoryRepository categories;
  private final ImageUploads uploads;

  public CategoryController(CategoryRepository categories, ImageUploads uploads) {
    this.categories = categories;
    this.uploads = uploads;
  }

  @AdminOnly
  @PostMapping("/upload-image")
  ResponseEntity<Map<String, Object>> uploadImage(@RequestPart(name = "image", required = false) MultipartFile image)
      throws IOException {
    if (image == null || image.isEmpty()) throw ApiException.badRequest("Image required");
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("imageUrl", uploads.save(image, "categories")));
  }

  @GetMapping
  @Transactional(readOnly = true)
  public List<Map<String, Object>> list() {
    Map<String, Long> counts = counts(true);
    return categories.findActiveOrdered().stream().map(c -> withCount(c, counts)).toList();
  }

  @AdminOnly
  @GetMapping("/all")
  @Transactional(readOnly = true)
  public List<Map<String, Object>> all() {
    Map<String, Long> counts = counts(false);
    return categories.findAllOrdered().stream().map(c -> withCount(c, counts)).toList();
  }

  @GetMapping("/{slug}")
  @Transactional(readOnly = true)
  public Map<String, Object> get(@PathVariable String slug) {
    Category c = categories.findBySlug(slug).orElseThrow(() -> ApiException.notFound("Category not found"));
    return withCount(c, counts(true));
  }

  @AdminOnly
  @PostMapping
  ResponseEntity<Map<String, Object>> create(@RequestBody(required = false) JsonNode json) {
    Body body = Body.of(json);
    Category c = new Category();
    c.setSlug(body.string("slug", true, 1, -1));
    c.setName(body.string("name", true, 1, -1));
    c.setDescription(body.string("description", false));
    c.setImageUrl(imageUrl(body));
    Integer sortOrder = body.integer("sortOrder", false);
    Boolean active = body.bool("isActive", false);
    body.throwIfInvalid();

    if (sortOrder != null) c.setSortOrder(sortOrder);
    if (active != null) c.setActive(active);
    return ResponseEntity.status(HttpStatus.CREATED).body(categories.saveAndFlush(c).toJson());
  }

  @AdminOnly
  @PutMapping("/{id}")
  @Transactional
  public Map<String, Object> update(@PathVariable String id, @RequestBody(required = false) JsonNode json) {
    Body body = Body.of(json);
    String slug = body.string("slug", false, 1, -1);
    String name = body.string("name", false, 1, -1);
    String description = body.string("description", false);
    String imageUrl = imageUrl(body);
    Integer sortOrder = body.integer("sortOrder", false);
    Boolean active = body.bool("isActive", false);
    body.requireAnyOf(FIELDS);
    body.throwIfInvalid();

    Category c = categories.findById(id).orElseThrow(() -> new IllegalStateException("Category " + id + " not found"));
    if (slug != null) c.setSlug(slug);
    if (name != null) c.setName(name);
    if (description != null) c.setDescription(description);
    if (imageUrl != null) c.setImageUrl(imageUrl);
    if (sortOrder != null) c.setSortOrder(sortOrder);
    if (active != null) c.setActive(active);
    return categories.saveAndFlush(c).toJson();
  }

  @AdminOnly
  @DeleteMapping("/{id}")
  @Transactional
  public Map<String, Object> delete(@PathVariable String id) {
    Category c = categories.findById(id).orElseThrow(() -> new IllegalStateException("Category " + id + " not found"));
    c.setActive(false);
    categories.saveAndFlush(c);
    return Map.of("ok", true);
  }

  private Map<String, Long> counts(boolean activeOnly) {
    Map<String, Long> counts = new HashMap<>();
    for (Object[] row : categories.countProductsBySlug(activeOnly)) {
      counts.put((String) row[0], (Long) row[1]);
    }
    return counts;
  }

  private static Map<String, Object> withCount(Category c, Map<String, Long> counts) {
    Map<String, Object> json = c.toJson();
    json.put("_count", Map.of("products", counts.getOrDefault(c.getSlug(), 0L)));
    return json;
  }

  private static String imageUrl(Body body) {
    return body.imageUrl("imageUrl", false, "/uploads/", "Must be an uploaded path or valid URL");
  }
}
