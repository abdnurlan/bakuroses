package az.bakuroses.payments;

import az.bakuroses.common.Body;
import az.bakuroses.common.Times;
import az.bakuroses.meta.MetaCapiService;
import az.bakuroses.orders.Order;
import az.bakuroses.orders.OrderRepositories.OrderRepository;
import az.bakuroses.orders.OrderStatus;
import az.bakuroses.payments.Payment.PaymentRepository;
import az.bakuroses.promo.PromoCode.PromoCodeRepository;
import az.bakuroses.realtime.OrderEvents;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class PaymentReconcileService {
  private static final Logger log = LoggerFactory.getLogger(PaymentReconcileService.class);
  private static final Set<String> TERMINAL_FAILURES = Set.of("DECLINED", "EXPIRED", "FAILED", "REVERSED");

  public record SettleResult(boolean ok, boolean changed, String reason) {
    static SettleResult ok(boolean changed) {
      return new SettleResult(true, changed, null);
    }

    static SettleResult fail(String reason) {
      return new SettleResult(false, false, reason);
    }
  }

  public record ReconcileResult(String status, String reason) {
  }

  private final OrderRepository orders;
  private final PaymentRepository payments;
  private final PromoCodeRepository promos;
  private final OrderEvents events;
  private final MetaCapiService meta;
  private final ChewickClient chewick;
  private final TransactionTemplate tx;

  public PaymentReconcileService(OrderRepository orders, PaymentRepository payments, PromoCodeRepository promos,
      OrderEvents events, MetaCapiService meta, ChewickClient chewick, TransactionTemplate tx) {
    this.orders = orders;
    this.payments = payments;
    this.promos = promos;
    this.events = events;
    this.meta = meta;
    this.chewick = chewick;
    this.tx = tx;
  }

  public SettleResult settleOrderPayment(String orderId, boolean paid, Double amount, String transactionId) {
    SettleResult result = tx.execute(status -> {
      Order order = orders.findById(orderId).orElse(null);
      if (order == null) return SettleResult.fail("Order not found");

      if (paid && amount != null && Math.abs(order.getTotal() - amount) > 0.01) {
        return SettleResult.fail("Amount mismatch: expected " + Body.jsNumber(order.getTotal()) + ", got "
            + Body.jsNumber(amount));
      }

      Payment payment = payments.findByOrderId(order.getId()).orElse(null);
      boolean wasAlreadyPaid = payment != null && payment.getStatus() == PaymentStatus.PAID;

      if (payment == null) {
        payment = new Payment(order.getId(), amount != null ? amount : order.getTotal(),
            paid ? PaymentStatus.PAID : PaymentStatus.FAILED);
        payment.setTransactionId(transactionId);
      } else {
        payment.setStatus(paid ? PaymentStatus.PAID : PaymentStatus.FAILED);
        if (transactionId != null && !transactionId.isEmpty()) payment.setTransactionId(transactionId);
      }
      payments.save(payment);

      if (!paid) return SettleResult.ok(!wasAlreadyPaid);

      order.setStatus(OrderStatus.CONFIRMED);
      orders.save(order);

      if (order.getPromoCodeId() != null && !wasAlreadyPaid) {
        promos.incrementUsed(order.getPromoCodeId(), Times.now());
      }
      return SettleResult.ok(!wasAlreadyPaid);
    });

    if (result.ok() && paid) {
      events.orderStatus(orderId, OrderStatus.CONFIRMED.name());

      meta.sendPurchase(orderId);
    }
    return result;
  }

  public ReconcileResult reconcileChewickPayment(String orderId, String knownTransactionId) throws Exception {
    Payment payment = payments.findByOrderId(orderId).orElse(null);
    if (payment == null) return new ReconcileResult("unknown", "No payment row for this order");

    if (knownTransactionId != null && !knownTransactionId.equals(payment.getTransactionId())) {
      payment.setTransactionId(knownTransactionId);
      payments.save(payment);
    }

    if (payment.getStatus() == PaymentStatus.PAID) return new ReconcileResult("COMPLETED", null);

    String lookupId = knownTransactionId != null ? knownTransactionId
        : payment.getTransactionId() != null ? payment.getTransactionId() : payment.getLinkId();
    if (lookupId == null) {
      return new ReconcileResult("unknown", "No Chewick link or transaction id stored for this order");
    }

    ChewickClient.Transaction txn = chewick.getTransactionStatus(lookupId);
    String transactionId = txn.transactionId() != null && !txn.transactionId().isEmpty() ? txn.transactionId() : lookupId;

    if ("COMPLETED".equals(txn.status())) {
      SettleResult result = settleOrderPayment(orderId, true, null, transactionId);
      if (!result.ok()) log.error("Chewick settle failed for order {}: {}", orderId, result.reason());
      return new ReconcileResult("COMPLETED", null);
    }

    if (TERMINAL_FAILURES.contains(txn.status())) {
      settleOrderPayment(orderId, false, null, transactionId);
    }
    return new ReconcileResult(txn.status(), null);
  }

  public String findOrderByChewickIds(String linkId, String transactionId) {
    List<String> candidates = new ArrayList<>();
    if (linkId != null && !linkId.isEmpty()) candidates.add(linkId);
    if (transactionId != null && !transactionId.isEmpty()) candidates.add(transactionId);
    if (candidates.isEmpty()) return null;

    List<Payment> found = payments.findByLinkOrTransactionId(candidates);
    return found.isEmpty() ? null : found.getFirst().getOrderId();
  }
}
