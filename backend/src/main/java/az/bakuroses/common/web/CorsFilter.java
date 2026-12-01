package az.bakuroses.common.web;

import az.bakuroses.common.AppEnv;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class CorsFilter extends OncePerRequestFilter {
  private static final List<String> OPEN_PATHS = List.of("/api/payments/callback", "/api/payments/chewick/callback");
  private static final String METHODS = "GET,HEAD,PUT,PATCH,POST,DELETE";

  private final Set<String> allowedOrigins = new LinkedHashSet<>();

  public CorsFilter(AppEnv env) {
    allowedOrigins.add(env.get("CLIENT_URL", "http://localhost:3000"));
    allowedOrigins.add("http://localhost:3000");
    allowedOrigins.add("http://localhost:3001");
    allowedOrigins.add("http://localhost:3002");
  }

  @Override
  protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
      throws ServletException, IOException {
    String origin = req.getHeader("Origin");
    if (origin != null && allowedOrigins.contains(origin)) {
      res.setHeader("Access-Control-Allow-Origin", origin);
    }
    res.addHeader("Vary", "Origin");
    res.setHeader("Access-Control-Allow-Credentials", "true");

    if ("OPTIONS".equalsIgnoreCase(req.getMethod())) {
      res.setHeader("Access-Control-Allow-Methods", METHODS);
      String requested = req.getHeader("Access-Control-Request-Headers");
      if (requested != null) {
        res.setHeader("Access-Control-Allow-Headers", requested);
        res.addHeader("Vary", "Access-Control-Request-Headers");
      }
      res.setStatus(HttpServletResponse.SC_NO_CONTENT);
      res.setContentLength(0);
      return;
    }

    if (OPEN_PATHS.stream().anyMatch(p -> req.getRequestURI().startsWith(p))) {
      res.setHeader("Access-Control-Allow-Origin", "*");
    }

    chain.doFilter(req, res);
  }
}
