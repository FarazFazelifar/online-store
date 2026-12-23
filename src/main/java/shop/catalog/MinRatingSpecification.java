package shop.catalog;

import java.util.UUID;
import java.util.function.ToDoubleFunction;
import shop.model.Product;

public final class MinRatingSpecification implements ProductSpecification {
    private final int minRating;
    private final ToDoubleFunction<UUID> ratingLookup;

    public MinRatingSpecification(int minRating, ToDoubleFunction<UUID> ratingLookup) {
        this.minRating = minRating;
        this.ratingLookup = ratingLookup;
    }

    @Override
    public boolean isSatisfiedBy(Product product) {
        return minRating == -1 || ratingLookup.applyAsDouble(product.getId()) >= minRating;
    }
}
