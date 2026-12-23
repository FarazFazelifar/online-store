package shop.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import shop.model.Review;
import shop.model.ReviewView;

public interface ReviewRepository {
    void saveReview(Review review);
    Optional<Review> findReviewById(UUID reviewId);
    boolean hasReview(UUID customerId, UUID productId);
    List<ReviewView> findApprovedViewsByProductId(UUID productId);
    void upsertRating(UUID productId, UUID customerId, int score);
    double averageRating(UUID productId);
}
