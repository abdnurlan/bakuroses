package az.bakuroses.catalog;

import az.bakuroses.admin.AdminOnly;
import az.bakuroses.admin.AdminSession;
import az.bakuroses.catalog.CatalogRepositories.ProductRepository;
import az.bakuroses.common.ApiException;
import az.bakuroses.common.Body;
import az.bakuroses.orders.OrderRepositories.OrderItemRepository;
import jakarta.persistence.criteria.Predicate;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/products")
public class ProductController {
  private static final String[] FIELDS = {
      "slug", "name", "subtitle", "stemNote", "price", "imageUrl", "category", "categorySlug", "isActive"};

  private final ProductRepository products;
  private final OrderItemRepository orderItems;
  private final AdminSession adminSession;
  private final ImageUploads uploads;

  public ProductController(ProductRepository products, OrderItemRepository orderItems,
      AdminSession adminSession, ImageUploads uploads) {
    this.products = products;
    this.orderItems = orderItems;
    this.adminSession = adminSession;
    this.uploads = uploads;
  }

  @GetMapping
  List<Map<String, Object>> list(HttpServletRequest req,
      @RequestParam(required = false) String admin,
      @RequestParam(required = false) String category,
      @RequestParam(required = false) String search,
      @RequestParam(required = false) String minPrice,
      @RequestParam(required = false) String maxPrice,
      @RequestParam(required = false) String sort) {
    boolean wantsAdminView = "1".equals(admin);
    boolean showAll = wantsAdminView && adminSession.hasSession(req);
    if (wantsAdminView && !showAll) throw new ApiException(HttpStatus.FORBIDDEN, "Forbidden");

    Specification<Product> spec = (root, query, cb) -> {
      List<Predicate> where = new ArrayList<>();
      if (!showAll) where.add(cb.isTrue(root.get("isActive")));

      if (search != null && !search.isEmpty()) {
        String like = "%" + escapeLike(search.toLowerCase()) + "%";
        where.add(cb.or(
            cb.like(cb.lower(root.get("name")), like, '\\'),
            cb.like(cb.lower(root.get("subtitle")), like, '\\'),
            cb.like(cb.lower(root.get("category")), like, '\\')));
      }

      if (category != null && !category.isEmpty()) {
        where.add(cb.or(
            cb.equal(root.get("categorySlug"), category),
            cb.equal(cb.lower(root.get("category")), category.toLowerCase())));
      }

      if (minPrice != null && !minPrice.isEmpty()) {
        where.add(cb.greaterThanOrEqualTo(root.get("price"), Double.parseDouble(minPrice)));
      }
      if (maxPrice != null && !maxPrice.isEmpty()) {
        where.add(cb.lessThanOrEqualTo(root.get("price"), Double.parseDouble(maxPrice)));
      }
      return cb.and(where.toArray(Predicate[]::new));
    };

    Sort order = switch (sort == null ? "" : sort) {
      case "price_asc" -> Sort.by("price").ascending();
      case "price_desc" -> Sort.by("price").descending();
      case "newest" -> Sort.by("createdAt").descending();
      default -> Sort.by("createdAt").ascending();
    };

    return products.findAll(spec, order).stream().map(Product::toJson).toList();
  }

  @GetMapping("/{id}")
  Map<String, Object> get(@PathVariable String id) {
    return products.findById(id).map(Product::toJson)
        .orElseThrow(() -> ApiException.notFound("Product not found"));
  }

  @AdminOnly
  @PostMapping("/upload-image")
  ResponseEntity<Map<String, Object>> uploadImage(@RequestPart(name = "image", required = false) MultipartFile image)
      throws IOException {
    if (image == null || image.isEmpty()) throw ApiException.badRequest("Image file is required");
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("imageUrl", uploads.save(image, "products")));
  }

  @AdminOnly
  @PostMapping
  ResponseEntity<Map<String, Object>> create(@RequestBody(required = false) JsonNode json) {
    Body body = Body.of(json);
    Product p = new Product();
    p.setSlug(body.string("slug", true, 1, -1));
    p.setName(body.string("name", true, 1, -1));
    p.setSubtitle(body.string("subtitle", false));
    p.setStemNote(body.string("stemNote", false));
    Double price = body.positive("price", true);
    p.setImageUrl(imageUrl(body, true));
    p.setCategory(body.string("category", true, 1, -1));
    p.setCategorySlug(body.string("categorySlug", false));
    Boolean active = body.bool("isActive", false);
    body.throwIfInvalid();

    p.setPrice(price);
    if (active != null) p.setActive(active);
    return ResponseEntity.status(HttpStatus.CREATED).body(products.saveAndFlush(p).toJson());
  }

  @AdminOnly
  @PutMapping("/{id}")
  @Transactional
  public Map<String, Object> update(@PathVariable String id, @RequestBody(required = false) JsonNode json) {
    Body body = Body.of(json);
    String slug = body.string("slug", false, 1, -1);
    String name = body.string("name", false, 1, -1);
    String subtitle = body.string("subtitle", false);
    String stemNote = body.string("stemNote", false);
    Double price = body.positive("price", false);
    String imageUrl = imageUrl(body, false);
    String category = body.string("category", false, 1, -1);
    String categorySlug = body.string("categorySlug", false);
    Boolean active = body.bool("isActive", false);
    body.requireAnyOf(FIELDS);
    body.throwIfInvalid();

    Product p = products.findById(id).orElseThrow(() -> new IllegalStateException("Product " + id + " not found"));
    if (slug != null) p.setSlug(slug);
    if (name != null) p.setName(name);
    if (subtitle != null) p.setSubtitle(subtitle);
    if (stemNote != null) p.setStemNote(stemNote);
    if (price != null) p.setPrice(price);
    if (imageUrl != null) p.setImageUrl(imageUrl);
    if (category != null) p.setCategory(category);
    if (categorySlug != null) p.setCategorySlug(categorySlug);
    if (active != null) p.setActive(active);
    return products.saveAndFlush(p).toJson();
  }

  @AdminOnly
  @DeleteMapping("/{id}")
  @Transactional
  public Map<String, Object> delete(@PathVariable String id) {
    if (orderItems.countByProductId(id) > 0) {
      Product p = products.findById(id).orElseThrow(() -> new IllegalStateException("Product " + id + " not found"));
      p.setActive(false);
      products.saveAndFlush(p);
      return Map.of("ok", true, "softDeleted", true);
    }
    if (!products.existsById(id)) throw new IllegalStateException("Product " + id + " not found");
    products.deleteById(id);
    products.flush();
    return Map.of("ok", true, "softDeleted", false);
  }

  private static String imageUrl(Body body, boolean required) {
    return body.imageUrl("imageUrl", required, "/uploads/products/",
        "Image must be an uploaded file path or a valid URL");
  }

  private static String escapeLike(String s) {
    return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}
