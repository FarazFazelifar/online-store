package shop.catalog;

import java.util.Comparator;
import shop.model.Product;
import shop.model.SortOption;

public final class NewestSortStrategy implements ProductSortStrategy {
    @Override
    public SortOption option() {
        return SortOption.NEWEST;
    }

    @Override
    public Comparator<Product> comparator() {
        return Comparator.comparing(Product::getCreatedAt).reversed();
    }
}
