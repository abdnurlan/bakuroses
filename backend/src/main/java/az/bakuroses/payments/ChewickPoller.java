package az.bakuroses.payments;

import az.bakuroses.orders.Order;
import az.bakuroses.orders.OrderRepositories.OrderRepository;
import az.bakuroses.orders.OrderStatus;
import jakarta.annotation.PreDestroy;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Component;

@Component
public class ChewickPoller {
  private static final Logger log = LoggerFactory.getLogger(ChewickPoller.class);

  private final PaymentConfig config;
  private final OrderRepository orders;
  private final PaymentReconcileService reconcile;
  private final AtomicBoolean running = new AtomicBoolean(false);
  private ScheduledExecutorService timer;

  public ChewickPoller(PaymentConfig config, OrderRepository orders, PaymentReconcileService reconcile) {
    this.config = config;
    this.orders = orders;
    this.reconcile = reconcile;
  }

  @EventListener(ApplicationReadyEvent.class)
  public synchronized void start() {
    if (!config.activeProvider().equals("chewick") || timer != null) return;

    PaymentConfig.ChewickConfig cfg = config.chewick();
    timer = Executors.newSingleThreadScheduledExecutor(r -> {
      Thread t = new Thread(r, "chewick-poller");
      t.setDaemon(true);
      return t;
    });
    timer.scheduleAtFixedRate(() -> tick(cfg.pollMaxAgeMinutes()),
        cfg.pollIntervalSeconds(), cfg.pollIntervalSeconds(), TimeUnit.SECONDS);
    log.info("🔁 Chewick status poller running every {}s", cfg.pollIntervalSeconds());
  }

  @PreDestroy
  public synchronized void stop() {
    if (timer == null) return;
    timer.shutdownNow();
    timer = null;
  }

  void tick(int maxAgeMinutes) {
    if (!running.compareAndSet(false, true)) return;
    try {
      Instant since = Instant.now().minusSeconds(maxAgeMinutes * 60L);
      List<Order> pending = orders.findChewickAwaitingPayment(OrderStatus.PENDING_PAYMENT, PaymentStatus.PENDING, since,
          Pageable.ofSize(100));

      for (Order order : pending) {
        try {
          PaymentReconcileService.ReconcileResult result = reconcile.reconcileChewickPayment(order.getId(), null);
          if ("COMPLETED".equals(result.status())) {
            log.info("✅ Chewick payment confirmed for order {}", order.getCode());
          }
        } catch (Exception e) {
          log.error("Chewick poll failed for order {}: {}", order.getCode(), e.getMessage());
        }
      }
    } catch (Exception e) {
      log.error("Chewick poller tick failed: {}", e.getMessage());
    } finally {
      running.set(false);
    }
  }
}
