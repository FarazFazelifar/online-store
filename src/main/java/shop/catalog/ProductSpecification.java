package shop.catalog;

import shop.model.Product;

@FunctionalInterface
public interface ProductSpecification {
    boolean isSatisfiedBy(Product product);

    default ProductSpecification and(ProductSpecification other) {
        return product -> this.isSatisfiedBy(product) && other.isSatisfiedBy(product);
    }

    static ProductSpecification all() {
        return product -> true;
    }
}
