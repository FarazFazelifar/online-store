package shop.service.impl;

import java.util.Objects;
import java.util.UUID;
import shop.model.GatewayResult;
import shop.model.Order;
import shop.model.PaymentStatus;
import shop.repository.OrderRepository;
import shop.repository.PaymentReceiptRepository;
import shop.security.PaymentGateway;
import shop.service.AuthService;
import shop.service.PaymentService;

public final class DefaultPaymentService implements PaymentService {
    private final AuthService authService;
    private final OrderRepository orderRepository;
    private final PaymentGateway paymentGateway;
    private final PaymentReceiptRepository receiptRepository;

    public DefaultPaymentService(
        AuthService authService,
        OrderRepository orderRepository,
        PaymentGateway paymentGateway,
        PaymentReceiptRepository receiptRepository
    ) {
        this.authService = authService;
        this.orderRepository = orderRepository;
        this.paymentGateway = paymentGateway;
        this.receiptRepository = receiptRepository;
    }

    @Override
    public GatewayResult simulateGatewayResult(UUID session, UUID orderId, PaymentStatus result) {
        Order order = requireOwnedOrder(session, orderId);
        return paymentGateway.simulateResult(
            order.getId(), order.getTotalMinor(), Objects.requireNonNull(result));
    }

    @Override
    public void recordVerifiedPayment(UUID session, GatewayResult result) {
        Objects.requireNonNull(result, "gateway result is required");
        Order order = requireOwnedOrder(session, result.orderId());
        if (!paymentGateway.verifySignature(result)) {
            throw new SecurityException("gateway result verification failed");
        }
        if (!receiptRepository.markReferenceUsed(result.reference())) {
            throw new IllegalStateException("gateway result already used");
        }
        order.recordPayment(result.status(), result.amountMinor());
        orderRepository.save(order);
    }

    @Override
    public void payDemo(UUID session, UUID orderId, PaymentStatus simulatedResult) {
        recordVerifiedPayment(session, simulateGatewayResult(session, orderId, simulatedResult));
    }

    private Order requireOwnedOrder(UUID session, UUID orderId) {
        UUID customerId = authService.requireAuthenticatedCustomer(session).getId();
        return orderRepository.findById(orderId)
            .filter(order -> order.getCustomerId().equals(customerId))
            .orElseThrow(() -> new IllegalArgumentException("order not found"));
    }
}
