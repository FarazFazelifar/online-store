package shop.catalog;

import shop.model.Product;

public final class CategorySpecification implements ProductSpecification {
    private final String category;

    public CategorySpecification(String category) {
        this.category = category;
    }

    @Override
    public boolean isSatisfiedBy(Product product) {
        return category == null || product.getCategory().equalsIgnoreCase(category);
    }
}
