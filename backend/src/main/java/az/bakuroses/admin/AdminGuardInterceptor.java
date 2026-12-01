package az.bakuroses.admin;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AdminGuardInterceptor implements HandlerInterceptor {
  private final AdminSession session;

  public AdminGuardInterceptor(AdminSession session) {
    this.session = session;
  }

  @Override
  public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
    if (!(handler instanceof HandlerMethod method)) return true;
    boolean guarded = method.hasMethodAnnotation(AdminOnly.class)
        || method.getBeanType().isAnnotationPresent(AdminOnly.class);
    if (!guarded || session.hasSession(req)) return true;

    res.setStatus(HttpServletResponse.SC_FORBIDDEN);
    res.setContentType(MediaType.APPLICATION_JSON_VALUE);
    res.setCharacterEncoding(StandardCharsets.UTF_8.name());
    res.getWriter().write("{\"error\":\"Forbidden\"}");
    return false;
  }
}
