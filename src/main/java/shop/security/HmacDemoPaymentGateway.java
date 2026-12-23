package shop.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Objects;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import shop.model.GatewayResult;
import shop.model.PaymentStatus;

public final class HmacDemoPaymentGateway implements PaymentGateway {
    private final byte[] signingKey = new byte[32];

    public HmacDemoPaymentGateway(SecureRandom random) {
        random.nextBytes(signingKey);
    }

    @Override
    public GatewayResult simulateResult(UUID orderId, long amountMinor, PaymentStatus status) {
        Objects.requireNonNull(orderId, "orderId is required");
        Objects.requireNonNull(status, "status is required");
        String reference = UUID.randomUUID().toString();
        String signature = sign(orderId, amountMinor, status, reference);
        return new GatewayResult(orderId, amountMinor, status, reference, signature);
    }

    @Override
    public boolean verifySignature(GatewayResult result) {
        if (result == null || result.signature() == null) {
            return false;
        }
        String expected = sign(
            result.orderId(), result.amountMinor(), result.status(), result.reference());
        return MessageDigest.isEqual(
            expected.getBytes(StandardCharsets.UTF_8),
            result.signature().getBytes(StandardCharsets.UTF_8));
    }

    private String sign(UUID orderId, long amount, PaymentStatus status, String reference) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(signingKey, "HmacSHA256"));
            String payload = orderId + ":" + amount + ":" + status + ":" + reference;
            return Base64.getEncoder().encodeToString(
                mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC signing failed", e);
        }
    }
}
