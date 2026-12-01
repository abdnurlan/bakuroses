package az.bakuroses.common;

import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class DataSourceConfig {
  @Bean
  DataSource dataSource(AppEnv env) {
    String raw = env.get("DATABASE_URL");
    if (raw == null || raw.isBlank()) {
      throw new IllegalStateException("DATABASE_URL is required, e.g. postgresql://user:pass@localhost:5432/bakuroses_db");
    }

    Jdbc jdbc = toJdbc(raw.trim());
    HikariDataSource ds = new HikariDataSource();
    ds.setJdbcUrl(jdbc.url());
    if (jdbc.user() != null) ds.setUsername(jdbc.user());
    if (jdbc.password() != null) ds.setPassword(jdbc.password());
    ds.setPoolName("bakuroses");
    return ds;
  }

  record Jdbc(String url, String user, String password) {
  }

  static Jdbc toJdbc(String databaseUrl) {
    if (databaseUrl.startsWith("jdbc:")) return new Jdbc(databaseUrl, null, null);

    URI uri = URI.create(databaseUrl);
    String user = null;
    String password = null;
    if (uri.getRawUserInfo() != null) {
      String[] parts = uri.getRawUserInfo().split(":", 2);
      user = decode(parts[0]);
      if (parts.length > 1) password = decode(parts[1]);
    }

    StringBuilder url = new StringBuilder("jdbc:postgresql://").append(uri.getHost());
    if (uri.getPort() > 0) url.append(':').append(uri.getPort());
    url.append(uri.getRawPath() == null || uri.getRawPath().isEmpty() ? "/" : uri.getRawPath());

    if (uri.getRawQuery() != null) {
      StringBuilder query = new StringBuilder();
      for (String param : uri.getRawQuery().split("&")) {
        String name = param.split("=", 2)[0];
        if (name.equals("schema")) {
          String value = param.contains("=") ? param.split("=", 2)[1] : "public";
          appendParam(query, "currentSchema=" + value);
        } else if (name.equals("sslmode") || name.equals("sslrootcert") || name.equals("application_name")) {
          appendParam(query, param);
        }
      }
      if (!query.isEmpty()) url.append('?').append(query);
    }
    return new Jdbc(url.toString(), user, password);
  }

  private static void appendParam(StringBuilder query, String param) {
    if (!query.isEmpty()) query.append('&');
    query.append(param);
  }

  private static String decode(String value) {
    return URLDecoder.decode(value.replace("+", "%2B"), StandardCharsets.UTF_8);
  }
}
