package shop.repository.memory;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import shop.model.Review;
import shop.model.ReviewStatus;
import shop.model.ReviewView;
import shop.repository.ReviewRepository;

public final class InMemoryReviewRepository implements ReviewRepository {
    private final Map<UUID, Review> reviews = new LinkedHashMap<>();
    private final Map<UUID, Map<UUID, Integer>> ratings = new HashMap<>();

    @Override
    public void saveReview(Review review) {
        reviews.put(review.id(), review);
    }

    @Override
    public Optional<Review> findReviewById(UUID reviewId) {
        return Optional.ofNullable(reviews.get(reviewId));
    }

    @Override
    public boolean hasReview(UUID customerId, UUID productId) {
        return reviews.values()
            .stream()
            .anyMatch(r -> r.customerId().equals(customerId) && r.productId().equals(productId));
    }

    @Override
    public List<ReviewView> findApprovedViewsByProductId(UUID productId) {
        return reviews.values()
            .stream()
            .filter(r -> r.productId().equals(productId) && r.status() == ReviewStatus.APPROVED)
            .map(r -> new ReviewView(r.productId(), r.text(), r.rating()))
            .toList();
    }

    @Override
    public void upsertRating(UUID productId, UUID customerId, int score) {
        ratings.computeIfAbsent(productId, key -> new HashMap<>()).put(customerId, score);
    }

    @Override
    public double averageRating(UUID productId) {
        return ratings.getOrDefault(productId, Map.of())
            .values()
            .stream()
            .mapToInt(Integer::intValue)
            .average()
            .orElse(0.0);
    }
}
