package shop.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import shop.model.Order;
import shop.model.OrderStatus;

public interface OrderRepository {
    void save(Order order);
    Optional<Order> findById(UUID id);
    List<Order> findByCustomerId(UUID customerId);
    List<Order> findAll();
    List<Order> findByStatus(OrderStatus status);
    boolean hasPaidPurchase(UUID customerId, UUID productId);
    long totalQuantityOrdered(UUID productId);
}
