package shop.model;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class Cart implements Snapshotable<Cart> {
    private final UUID customerId;
    private final Map<UUID, Integer> quantities = new LinkedHashMap<>();

    public Cart(UUID customerId) {
        this.customerId = Objects.requireNonNull(customerId, "customerId is required");
    }

    private Cart(Cart source) {
        this.customerId = source.customerId;
        this.quantities.putAll(source.quantities);
    }

    public UUID getCustomerId() {
        return customerId;
    }

    public Map<UUID, Integer> getQuantities() {
        return new LinkedHashMap<>(quantities);
    }

    public boolean isEmpty() {
        return quantities.isEmpty();
    }

    public void add(Product product, int quantity) {
        if (!product.canPurchase(quantity)) {
            throw new IllegalArgumentException("product unavailable or quantity exceeds stock");
        }
        long total = (long) quantities.getOrDefault(product.getId(), 0) + quantity;
        if (total > product.getStock()) {
            throw new IllegalArgumentException("quantity exceeds stock");
        }
        quantities.put(product.getId(), (int) total);
    }

    public void setQuantity(Product product, int quantity) {
        if (!product.canPurchase(quantity)) {
            throw new IllegalArgumentException("invalid quantity or unavailable product");
        }
        quantities.put(product.getId(), quantity);
    }

    public boolean remove(UUID productId) {
        return quantities.remove(productId) != null;
    }

    public void clear() {
        quantities.clear();
    }

    public long total(Map<UUID, Product> products) {
        long total = 0;
        for (var item : quantities.entrySet()) {
            Product product = products.get(item.getKey());
            if (product == null || !product.isActive() || product.getPriceMinor() < 0
                || item.getValue() < 1) {
                throw new IllegalStateException("cart contains an invalid item");
            }
            total = Math.addExact(
                total, Math.multiplyExact(product.getPriceMinor(), item.getValue()));
        }
        return total;
    }

    @Override
    public Cart snapshot() {
        return new Cart(this);
    }
}
