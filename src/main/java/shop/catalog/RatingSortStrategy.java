package shop.catalog;

import java.util.Comparator;
import shop.model.Product;
import shop.model.SortOption;
import shop.repository.ReviewRepository;

public final class RatingSortStrategy implements ProductSortStrategy {
    private final ReviewRepository reviewRepository;

    public RatingSortStrategy(ReviewRepository reviewRepository) {
        this.reviewRepository = reviewRepository;
    }

    @Override
    public SortOption option() {
        return SortOption.RATING;
    }

    @Override
    public Comparator<Product> comparator() {
        return Comparator.<Product>comparingDouble(
            product -> reviewRepository.averageRating(product.getId())).reversed();
    }
}
