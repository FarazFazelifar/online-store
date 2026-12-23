package shop.service;

import java.util.List;
import shop.model.Order;
import shop.model.OrderStatus;

public interface ManagerOrderService {
    List<Order> managerOrders(String managerKey, OrderStatus status);
}
