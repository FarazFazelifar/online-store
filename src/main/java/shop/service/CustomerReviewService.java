package shop.service;

import java.util.List;
import java.util.UUID;
import shop.model.Review;
import shop.model.ReviewView;

public interface CustomerReviewService {
    Review submitReview(UUID session, UUID productId, String text, int rating);
    void rateProduct(UUID session, UUID productId, int score);
    List<ReviewView> approvedReviews(UUID productId);
    double averageRating(UUID productId);
}
