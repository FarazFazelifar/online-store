package shop.security;

import java.util.UUID;
import shop.model.GatewayResult;
import shop.model.PaymentStatus;

public interface PaymentGateway {
    GatewayResult simulateResult(UUID orderId, long amountMinor, PaymentStatus status);
    boolean verifySignature(GatewayResult result);
}
