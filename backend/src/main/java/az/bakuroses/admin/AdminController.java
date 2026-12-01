package az.bakuroses.admin;

import az.bakuroses.common.ApiException;
import az.bakuroses.orders.OrderRepositories.OrderRepository;
import az.bakuroses.orders.OrderStatus;
import az.bakuroses.orders.OrderViews;
import az.bakuroses.orders.OrderViews.Include;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
  private static final List<OrderStatus> REVENUE_STATUSES =
      List.of(OrderStatus.CONFIRMED, OrderStatus.PREPARING, OrderStatus.ON_THE_WAY, OrderStatus.DELIVERED);

  private final AdminSession session;
  private final OrderRepository orders;
  private final OrderViews views;

  public AdminController(AdminSession session, OrderRepository orders, OrderViews views) {
    this.session = session;
    this.orders = orders;
    this.views = views;
  }

  @PostMapping("/login")
  Map<String, Object> login(@RequestBody(required = false) JsonNode body, HttpServletResponse res) {
    JsonNode password = body == null ? null : body.get("password");
    if (password == null || !password.isString() || password.asString().isEmpty()
        || !session.verifyPassword(password.asString())) {
      throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
    }
    session.setCookie(res, session.createToken());
    return Map.of("ok", true);
  }

  @PostMapping("/logout")
  Map<String, Object> logout(HttpServletResponse res) {
    session.clearCookie(res);
    return Map.of("ok", true);
  }

  @GetMapping("/me")
  Map<String, Object> me(HttpServletRequest req) {
    return Map.of("authed", session.hasSession(req));
  }

  @AdminOnly
  @GetMapping("/dashboard")
  Map<String, Object> dashboard() {
    Map<String, Object> res = new LinkedHashMap<>();
    res.put("totalOrders", orders.countByStatusNot(OrderStatus.PENDING_PAYMENT));
    res.put("totalRevenue", orders.sumTotalByStatusIn(REVENUE_STATUSES));
    res.put("recentOrders", views.views(orders.findTop10ByStatusNotOrderByCreatedAtDesc(OrderStatus.PENDING_PAYMENT),
        Include.ZONE, Include.ITEMS));
    return res;
  }
}
