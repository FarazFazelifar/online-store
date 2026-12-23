package shop.model;

import java.util.UUID;

public record GatewayResult(
    UUID orderId,
    long amountMinor,
    PaymentStatus status,
    String reference,
    String signature
) {}
