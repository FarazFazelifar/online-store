package shop.catalog;

import java.util.Comparator;
import shop.model.Product;
import shop.model.SortOption;

public interface ProductSortStrategy {
    SortOption option();
    Comparator<Product> comparator();
}
