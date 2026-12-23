package shop.service.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import shop.model.Address;
import shop.model.Cart;
import shop.model.Customer;
import shop.model.Order;
import shop.model.OrderLine;
import shop.model.OrderStatus;
import shop.model.Product;
import shop.repository.CartRepository;
import shop.repository.OrderRepository;
import shop.repository.ProductRepository;
import shop.security.ManagerAuthorizer;
import shop.service.AuthService;
import shop.service.CustomerOrderService;
import shop.service.ManagerOrderService;

public final class DefaultOrderService implements CustomerOrderService, ManagerOrderService {
    private final AuthService authService;
    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final ManagerAuthorizer managerAuthorizer;

    public DefaultOrderService(
        AuthService authService,
        CartRepository cartRepository,
        ProductRepository productRepository,
        OrderRepository orderRepository,
        ManagerAuthorizer managerAuthorizer
    ) {
        this.authService = authService;
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.managerAuthorizer = managerAuthorizer;
    }

    @Override
    public Order checkout(UUID session, Address shippingAddress) {
        Customer customer = authService.requireAuthenticatedCustomer(session);
        if (!customer.ownsAddress(shippingAddress)) {
            throw new IllegalArgumentException("shipping address is not owned by customer");
        }
        Cart cart = cartRepository.findByCustomerId(customer.getId())
            .orElseThrow(() -> new IllegalArgumentException("customer not found"));
        if (cart.isEmpty()) {
            throw new IllegalStateException("cart is empty");
        }
        List<OrderLine> lines = new ArrayList<>();
        for (var entry : cart.getQuantities().entrySet()) {
            Product product = productRepository.findById(entry.getKey())
                .filter(Product::isActive)
                .orElseThrow(() -> new IllegalArgumentException("product unavailable"));
            if (!product.canPurchase(entry.getValue())) {
                throw new IllegalStateException("product unavailable or stock changed");
            }
            lines.add(new OrderLine(
                product.getId(), product.getName(), entry.getValue(), product.getPriceMinor()));
        }
        long total = cart.total(productRepository.findAllAsMap());
        Order order = new Order(customer.getId(), lines, shippingAddress, total);
        for (OrderLine line : lines) {
            Product product = productRepository.findById(line.productId())
                .orElseThrow(() -> new IllegalArgumentException("product unavailable"));
            product.changeStock(-line.quantity());
            productRepository.save(product);
        }
        orderRepository.save(order);
        cart.clear();
        cartRepository.save(cart);
        return order.snapshot();
    }

    @Override
    public List<Order> orders(UUID session) {
        UUID customerId = authService.requireAuthenticatedCustomer(session).getId();
        return orderRepository.findByCustomerId(customerId)
            .stream()
            .map(Order::snapshot)
            .toList();
    }

    @Override
    public Order orderDetails(UUID session, UUID orderId) {
        UUID customerId = authService.requireAuthenticatedCustomer(session).getId();
        Order order = orderRepository.findById(orderId)
            .filter(candidate -> candidate.getCustomerId().equals(customerId))
            .orElseThrow(() -> new IllegalArgumentException("order not found"));
        return order.snapshot();
    }

    @Override
    public List<Order> managerOrders(String managerKey, OrderStatus status) {
        managerAuthorizer.requireManagerId(managerKey);
        return orderRepository.findByStatus(status)
            .stream()
            .map(Order::snapshot)
            .toList();
    }
}
