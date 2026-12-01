package az.bakuroses.seed;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class Seeder {
  private static final Logger log = LoggerFactory.getLogger(Seeder.class);

  private final JdbcTemplate jdbc;
  private final TransactionTemplate tx;
  private final JsonMapper json;
  private final Environment env;

  public Seeder(JdbcTemplate jdbc, TransactionTemplate tx, JsonMapper json, Environment env) {
    this.jdbc = jdbc;
    this.tx = tx;
    this.json = json;
    this.env = env;
  }

  @EventListener(ApplicationReadyEvent.class)
  public void seedOnStart() {
    if ("true".equals(env.getProperty("SEED_ON_START"))) {
      log.info("→ seeding database");
      try {
        run();
      } catch (RuntimeException e) {
        log.error("  seed failed, continuing", e);
      }
    }
  }

  public void run() {
    JsonNode data;
    try (InputStream in = new ClassPathResource("seed/seed.json").getInputStream()) {
      data = json.readTree(in);
    } catch (IOException e) {
      throw new IllegalStateException("Cannot read seed/seed.json", e);
    }

    Timestamp now = Timestamp.from(Instant.now().truncatedTo(ChronoUnit.MILLIS));

    tx.executeWithoutResult(status -> {
      for (JsonNode c : data.get("categories")) {
        jdbc.update("""
            INSERT INTO "Category" ("id", "slug", "name", "description", "imageUrl", "sortOrder", "isActive", "createdAt", "updatedAt")
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT ("id") DO UPDATE SET "slug" = EXCLUDED."slug", "name" = EXCLUDED."name",
              "description" = EXCLUDED."description", "imageUrl" = EXCLUDED."imageUrl",
              "sortOrder" = EXCLUDED."sortOrder", "isActive" = EXCLUDED."isActive", "updatedAt" = EXCLUDED."updatedAt"
            """,
            text(c, "id"), text(c, "slug"), text(c, "name"), text(c, "description"), text(c, "imageUrl"),
            c.get("sortOrder").asInt(), c.get("isActive").asBoolean(), now, now);
      }

      jdbc.update("DELETE FROM \"OrderItem\"");
      jdbc.update("DELETE FROM \"Product\"");

      for (JsonNode p : data.get("products")) {
        jdbc.update("""
            INSERT INTO "Product" ("id", "slug", "name", "subtitle", "stemNote", "price", "imageUrl", "category", "categorySlug", "isActive", "createdAt", "updatedAt")
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, true, ?, ?)
            """,
            text(p, "id"), text(p, "slug"), text(p, "name"), text(p, "subtitle"), text(p, "stemNote"),
            p.get("price").asDouble(), text(p, "imageUrl"), text(p, "category"), text(p, "categorySlug"), now, now);
      }

      for (JsonNode z : data.get("zones")) {
        jdbc.update("""
            INSERT INTO "Zone" ("id", "name", "centerLat", "centerLng", "radiusKm", "deliveryFee", "color", "isActive", "createdAt")
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT ("id") DO UPDATE SET "name" = EXCLUDED."name", "centerLat" = EXCLUDED."centerLat",
              "centerLng" = EXCLUDED."centerLng", "radiusKm" = EXCLUDED."radiusKm",
              "deliveryFee" = EXCLUDED."deliveryFee", "color" = EXCLUDED."color", "isActive" = EXCLUDED."isActive"
            """,
            text(z, "id"), text(z, "name"), z.get("centerLat").asDouble(), z.get("centerLng").asDouble(),
            z.get("radiusKm").asDouble(), z.get("deliveryFee").asDouble(), text(z, "color"),
            z.get("isActive").asBoolean(), now);
      }
    });

    log.info("Seed complete.");
  }

  private static String text(JsonNode node, String field) {
    JsonNode v = node.get(field);
    return v == null || v.isNull() ? null : v.asString();
  }
}
