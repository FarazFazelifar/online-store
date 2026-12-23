package shop.model;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class Order implements Snapshotable<Order> {
    private final UUID id;
    private final UUID customerId;
    private final List<OrderLine> lines;
    private final Address shippingAddress;
    private final long totalMinor;
    private OrderStatus status = OrderStatus.UNPAID;
    private PaymentStatus paymentStatus;

    public Order(
        UUID customerId, List<OrderLine> lines, Address shippingAddress, long totalMinor
    ) {
        this.id = UUID.randomUUID();
        this.customerId = Objects.requireNonNull(customerId, "customerId is required");
        if (lines == null || lines.isEmpty() || totalMinor < 0) {
            throw new IllegalArgumentException("order requires items and nonnegative total");
        }
        this.lines = List.copyOf(lines);
        this.shippingAddress = Objects.requireNonNull(shippingAddress, "shippingAddress required");
        this.totalMinor = totalMinor;
    }

    private Order(Order source) {
        this.id = source.id;
        this.customerId = source.customerId;
        this.lines = source.lines;
        this.shippingAddress = source.shippingAddress;
        this.totalMinor = source.totalMinor;
        this.status = source.status;
        this.paymentStatus = source.paymentStatus;
    }

    public UUID getId() { return id; }
    public UUID getCustomerId() { return customerId; }
    public List<OrderLine> getLines() { return lines; }
    public Address getShippingAddress() { return shippingAddress; }
    public long getTotalMinor() { return totalMinor; }
    public OrderStatus getStatus() { return status; }
    public PaymentStatus getPaymentStatus() { return paymentStatus; }

    public void recordPayment(PaymentStatus result, long amountMinor) {
        if (paymentStatus == PaymentStatus.SUCCESS) {
            throw new IllegalStateException("payment already recorded");
        }
        if (amountMinor != totalMinor) {
            throw new IllegalArgumentException("payment amount differs from order total");
        }
        paymentStatus = Objects.requireNonNull(result, "payment result is required");
        if (result == PaymentStatus.SUCCESS) {
            status = OrderStatus.PAID;
        }
    }

    @Override
    public Order snapshot() {
        return new Order(this);
    }
}
