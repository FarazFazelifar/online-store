package shop.service;

import java.util.UUID;
import shop.model.GatewayResult;
import shop.model.PaymentStatus;

public interface PaymentService {
    GatewayResult simulateGatewayResult(UUID session, UUID orderId, PaymentStatus result);
    void recordVerifiedPayment(UUID session, GatewayResult result);
    void payDemo(UUID session, UUID orderId, PaymentStatus simulatedResult);
}
