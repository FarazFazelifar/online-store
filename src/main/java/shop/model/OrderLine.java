package shop.model;

import java.util.Objects;
import java.util.UUID;

public record OrderLine(UUID productId, String productName, int quantity, long unitPriceMinor) {
    public OrderLine {
        Objects.requireNonNull(productId, "productId is required");
        productName = ValidationUtils.required(productName, "product name");
        if (quantity < 1 || unitPriceMinor < 0) {
            throw new IllegalArgumentException("invalid order line");
        }
    }

    public long totalMinor() {
        return Math.multiplyExact(quantity, unitPriceMinor);
    }
}
