package shop.repository.memory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import shop.model.Order;
import shop.model.OrderLine;
import shop.model.OrderStatus;
import shop.repository.OrderRepository;

public final class InMemoryOrderRepository implements OrderRepository {
    private final Map<UUID, Order> orders = new LinkedHashMap<>();

    @Override
    public void save(Order order) {
        orders.put(order.getId(), order);
    }

    @Override
    public Optional<Order> findById(UUID id) {
        return Optional.ofNullable(orders.get(id));
    }

    @Override
    public List<Order> findByCustomerId(UUID customerId) {
        return orders.values()
            .stream()
            .filter(order -> order.getCustomerId().equals(customerId))
            .toList();
    }

    @Override
    public List<Order> findAll() {
        return List.copyOf(orders.values());
    }

    @Override
    public List<Order> findByStatus(OrderStatus status) {
        return orders.values()
            .stream()
            .filter(order -> status == null || order.getStatus() == status)
            .toList();
    }

    @Override
    public boolean hasPaidPurchase(UUID customerId, UUID productId) {
        return orders.values()
            .stream()
            .filter(order -> order.getCustomerId().equals(customerId)
                && order.getStatus() == OrderStatus.PAID)
            .flatMap(order -> order.getLines().stream())
            .anyMatch(line -> line.productId().equals(productId));
    }

    @Override
    public long totalQuantityOrdered(UUID productId) {
        return orders.values()
            .stream()
            .flatMap(order -> order.getLines().stream())
            .filter(line -> line.productId().equals(productId))
            .mapToLong(OrderLine::quantity)
            .sum();
    }
}
