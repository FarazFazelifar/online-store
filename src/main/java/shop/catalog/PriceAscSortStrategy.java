package shop.catalog;

import java.util.Comparator;
import shop.model.Product;
import shop.model.SortOption;

public final class PriceAscSortStrategy implements ProductSortStrategy {
    @Override
    public SortOption option() {
        return SortOption.PRICE_ASC;
    }

    @Override
    public Comparator<Product> comparator() {
        return Comparator.comparingLong(Product::getPriceMinor);
    }
}
