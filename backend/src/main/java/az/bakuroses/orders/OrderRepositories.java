package az.bakuroses.orders;

import az.bakuroses.payments.PaymentStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public final class OrderRepositories {
  private OrderRepositories() {
  }

  public interface OrderRepository extends JpaRepository<Order, String> {
    Optional<Order> findByCode(String code);

    Page<Order> findByStatusNot(OrderStatus status, Pageable page);

    Page<Order> findByStatus(OrderStatus status, Pageable page);

    long countByStatusNot(OrderStatus status);

    List<Order> findTop10ByStatusNotOrderByCreatedAtDesc(OrderStatus status);

    @Query("select coalesce(sum(o.total), 0) from CustomerOrder o where o.status in :statuses")
    double sumTotalByStatusIn(Collection<OrderStatus> statuses);

    @Query("select o from CustomerOrder o where o.status = :status and o.paymentType = 'chewick'"
        + " and o.createdAt >= :since and exists (select p from Payment p where p.orderId = o.id"
        + " and p.status = :paymentStatus and (p.transactionId is not null or p.linkId is not null))")
    List<Order> findChewickAwaitingPayment(OrderStatus status, PaymentStatus paymentStatus, Instant since,
        Pageable page);

    @Modifying
    @Transactional
    @Query("update CustomerOrder o set o.metaPurchaseSentAt = :at where o.id = :id and o.metaPurchaseSentAt is null")
    int claimMetaPurchase(String id, Instant at);

    @Modifying
    @Transactional
    @Query("update CustomerOrder o set o.metaPurchaseSentAt = null where o.id = :id")
    int releaseMetaPurchase(String id);

    @Modifying
    @Transactional
    @Query("update CustomerOrder o set o.status = :status, o.updatedAt = :at where o.id = :id")
    int updateStatus(String id, OrderStatus status, Instant at);
  }

  public interface OrderItemRepository extends JpaRepository<OrderItem, String> {
    List<OrderItem> findByOrderIdIn(Collection<String> orderIds);

    List<OrderItem> findByOrderId(String orderId);

    long countByProductId(String productId);

    @Modifying
    @Transactional
    @Query("delete from OrderItem")
    int deleteAllItems();
  }
}
