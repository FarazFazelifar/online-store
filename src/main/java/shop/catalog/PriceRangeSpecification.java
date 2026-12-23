package shop.catalog;

import shop.model.Product;

public final class PriceRangeSpecification implements ProductSpecification {
    private final long minPrice;
    private final long maxPrice;

    public PriceRangeSpecification(long minPrice, long maxPrice) {
        this.minPrice = minPrice;
        this.maxPrice = maxPrice;
    }

    @Override
    public boolean isSatisfiedBy(Product product) {
        return product.getPriceMinor() >= minPrice && product.getPriceMinor() <= maxPrice;
    }
}
