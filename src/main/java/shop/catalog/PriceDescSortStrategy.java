package shop.catalog;

import java.util.Comparator;
import shop.model.Product;
import shop.model.SortOption;

public final class PriceDescSortStrategy implements ProductSortStrategy {
    @Override
    public SortOption option() {
        return SortOption.PRICE_DESC;
    }

    @Override
    public Comparator<Product> comparator() {
        return Comparator.comparingLong(Product::getPriceMinor).reversed();
    }
}
