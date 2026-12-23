package shop.catalog;

import shop.model.Product;

public final class AvailabilitySpecification implements ProductSpecification {
    private final boolean availableOnly;

    public AvailabilitySpecification(boolean availableOnly) {
        this.availableOnly = availableOnly;
    }

    @Override
    public boolean isSatisfiedBy(Product product) {
        return !availableOnly || product.getStock() > 0;
    }
}
