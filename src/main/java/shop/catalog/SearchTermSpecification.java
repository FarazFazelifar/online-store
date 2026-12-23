package shop.catalog;

import java.util.Locale;
import shop.model.Product;

public final class SearchTermSpecification implements ProductSpecification {
    private final String normalizedQuery;

    public SearchTermSpecification(String normalizedQuery) {
        this.normalizedQuery = normalizedQuery;
    }

    @Override
    public boolean isSatisfiedBy(Product product) {
        String haystack = (product.getName() + " " + product.getDescription() + " "
            + product.getCategory()).toLowerCase(Locale.ROOT);
        return haystack.contains(normalizedQuery);
    }
}
