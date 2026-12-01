package az.bakuroses.promo;

import az.bakuroses.admin.AdminOnly;
import az.bakuroses.catalog.CatalogRepositories.ProductRepository;
import az.bakuroses.catalog.Product;
import az.bakuroses.common.ApiException;
import az.bakuroses.common.Body;
import az.bakuroses.common.Money;
import az.bakuroses.orders.LineItems;
import az.bakuroses.promo.PromoCode.PromoCodeRepository;
import java.time.Instant;
import java.util.LinkedHashMap;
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
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/promo-codes")
public class PromoCodeController {
  private static final String[] UPDATE_FIELDS = {
      "discountType", "discountValue", "minOrderAmount", "maxUses", "isActive", "expiresAt"};

  private final PromoCodeRepository promos;
  private final ProductRepository products;

  public PromoCodeController(PromoCodeRepository promos, ProductRepository products) {
    this.promos = promos;
    this.products = products;
  }

  @PostMapping("/validate")
  Map<String, Object> validate(@RequestBody(required = false) JsonNode json) {
    Body body = Body.of(json);
    String code = body.string("code", true, 2, 32);
    List<LineItems.Line> items = LineItems.parse(body);
    body.throwIfInvalid();

    PromoCode promo = promos.findByCode(code.toUpperCase().trim()).orElse(null);
    if (promo == null || !promo.isActive()) {
      throw ApiException.notFound("Promokod tapılmadı və ya aktiv deyil");
    }
    if (promo.getExpiresAt() != null && promo.getExpiresAt().isBefore(Instant.now())) {
      throw ApiException.badRequest("Promokodun müddəti bitib");
    }
    if (promo.getMaxUses() != null && promo.getUsedCount() >= promo.getMaxUses()) {
      throw ApiException.badRequest("Promokodun istifadə limiti dolub");
    }

    List<Product> found = products.findActiveByIdIn(LineItems.productIds(items));
    if (found.size() != LineItems.productIds(items).size()) {
      throw ApiException.badRequest("One or more products are unavailable");
    }
    double subtotal = LineItems.subtotal(items, found);

    if (promo.getMinOrderAmount() != null && subtotal < promo.getMinOrderAmount()) {
      throw ApiException.badRequest("Minimum sifariş məbləği " + Body.jsNumber(promo.getMinOrderAmount()) + " ₼ olmalıdır");
    }

    double discount = promo.rawDiscountFor(subtotal);
    Map<String, Object> res = new LinkedHashMap<>();
    res.put("valid", true);
    res.put("promoCodeId", promo.getId());
    res.put("discountType", promo.getDiscountType());
    res.put("discountValue", promo.getDiscountValue());
    res.put("discountAmount", Money.round2(discount));
    res.put("finalTotal", Money.round2(subtotal - discount));
    return res;
  }

  @AdminOnly
  @GetMapping
  List<Map<String, Object>> list() {
    return promos.findAllByOrderByCreatedAtDesc().stream().map(PromoCode::toJson).toList();
  }

  @AdminOnly
  @PostMapping
  ResponseEntity<Map<String, Object>> create(@RequestBody(required = false) JsonNode json) {
    Body body = Body.of(json);
    String code = body.string("code", true, 2, 32);
    String discountType = body.oneOf("discountType", true, "percent", "fixed");
    Double discountValue = body.positive("discountValue", true);
    Body.Nullable<Double> minOrderAmount = body.nullablePositive("minOrderAmount");
    Body.Nullable<Integer> maxUses = body.nullablePositiveInt("maxUses");
    Boolean active = body.bool("isActive", false);
    Body.Nullable<Instant> expiresAt = body.nullableDatetime("expiresAt");
    if (body.valid() && "percent".equals(discountType) && discountValue > 100) {
      body.addIssue(List.of("discountValue"), "Percent discount cannot exceed 100");
    }
    body.throwIfInvalid();

    String upper = code.toUpperCase();
    if (promos.findByCode(upper).isPresent()) {
      throw new ApiException(HttpStatus.CONFLICT, "Bu kod artıq mövcuddur");
    }

    PromoCode promo = new PromoCode();
    promo.setCode(upper);
    promo.setDiscountType(discountType);
    promo.setDiscountValue(discountValue);
    promo.setMinOrderAmount(minOrderAmount.value());
    promo.setMaxUses(maxUses.value());
    promo.setActive(active == null || active);
    promo.setExpiresAt(expiresAt.value());
    return ResponseEntity.status(HttpStatus.CREATED).body(promos.saveAndFlush(promo).toJson());
  }

  @AdminOnly
  @PutMapping("/{id}")
  @Transactional
  public Map<String, Object> update(@PathVariable String id, @RequestBody(required = false) JsonNode json) {
    Body body = Body.of(json);
    String discountType = body.oneOf("discountType", false, "percent", "fixed");
    Double discountValue = body.positive("discountValue", false);
    Body.Nullable<Double> minOrderAmount = body.nullablePositive("minOrderAmount");
    Body.Nullable<Integer> maxUses = body.nullablePositiveInt("maxUses");
    Boolean active = body.bool("isActive", false);
    Body.Nullable<Instant> expiresAt = body.nullableDatetime("expiresAt");
    body.requireAnyOf(UPDATE_FIELDS);
    if (body.valid() && "percent".equals(discountType) && discountValue != null && discountValue > 100) {
      body.addIssue(List.of("discountValue"), "Percent discount cannot exceed 100");
    }
    body.throwIfInvalid();

    PromoCode promo = promos.findById(id).orElseThrow(() -> new IllegalStateException("Promo code " + id + " not found"));
    if (discountType != null) promo.setDiscountType(discountType);
    if (discountValue != null) promo.setDiscountValue(discountValue);
    if (minOrderAmount.present()) promo.setMinOrderAmount(minOrderAmount.value());
    if (maxUses.present()) promo.setMaxUses(maxUses.value());
    if (active != null) promo.setActive(active);
    if (expiresAt.present()) promo.setExpiresAt(expiresAt.value());
    return promos.saveAndFlush(promo).toJson();
  }

  @AdminOnly
  @DeleteMapping("/{id}")
  @Transactional
  public Map<String, Object> delete(@PathVariable String id) {
    if (!promos.existsById(id)) throw new IllegalStateException("Promo code " + id + " not found");
    promos.deleteById(id);
    promos.flush();
    return Map.of("ok", true);
  }
}
