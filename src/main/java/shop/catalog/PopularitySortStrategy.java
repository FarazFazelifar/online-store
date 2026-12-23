package shop.catalog;

import java.util.Comparator;
import shop.model.Product;
import shop.model.SortOption;
import shop.repository.OrderRepository;

public final class PopularitySortStrategy implements ProductSortStrategy {
    private final OrderRepository orderRepository;

    public PopularitySortStrategy(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Override
    public SortOption option() {
        return SortOption.POPULARITY;
    }

    @Override
    public Comparator<Product> comparator() {
        return Comparator.<Product>comparingLong(
            product -> orderRepository.totalQuantityOrdered(product.getId())).reversed();
    }
}
