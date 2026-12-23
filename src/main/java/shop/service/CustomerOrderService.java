package shop.service;

import java.util.List;
import java.util.UUID;
import shop.model.Address;
import shop.model.Order;

public interface CustomerOrderService {
    Order checkout(UUID session, Address shippingAddress);
    List<Order> orders(UUID session);
    Order orderDetails(UUID session, UUID orderId);
}
