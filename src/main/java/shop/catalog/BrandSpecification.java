package shop.catalog;

import shop.model.Product;

public final class BrandSpecification implements ProductSpecification {
    private final String brand;

    public BrandSpecification(String brand) {
        this.brand = brand;
    }

    @Override
    public boolean isSatisfiedBy(Product product) {
        return brand == null || brand.isBlank() || product.getBrand().equalsIgnoreCase(brand);
    }
}
