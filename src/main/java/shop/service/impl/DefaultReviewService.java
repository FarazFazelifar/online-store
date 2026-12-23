package shop.service.impl;

import java.util.List;
import java.util.UUID;
import shop.model.Product;
import shop.model.Review;
import shop.model.ReviewStatus;
import shop.model.ReviewView;
import shop.repository.OrderRepository;
import shop.repository.ProductRepository;
import shop.repository.ReviewRepository;
import shop.security.ManagerAuthorizer;
import shop.service.AuthService;
import shop.service.CustomerReviewService;
import shop.service.ReviewModerationService;

public final class DefaultReviewService
    implements CustomerReviewService, ReviewModerationService {
    private static final int MAX_REVIEW_LENGTH = 1_000;

    private final AuthService authService;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final ReviewRepository reviewRepository;
    private final ManagerAuthorizer managerAuthorizer;

    public DefaultReviewService(
        AuthService authService,
        ProductRepository productRepository,
        OrderRepository orderRepository,
        ReviewRepository reviewRepository,
        ManagerAuthorizer managerAuthorizer
    ) {
        this.authService = authService;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.reviewRepository = reviewRepository;
        this.managerAuthorizer = managerAuthorizer;
    }

    @Override
    public Review submitReview(UUID session, UUID productId, String text, int rating) {
        UUID customerId = authService.requireAuthenticatedCustomer(session).getId();
        requireActiveProduct(productId);
        if (reviewRepository.hasReview(customerId, productId)) {
            throw new IllegalStateException("review already submitted for this product");
        }
        if (!orderRepository.hasPaidPurchase(customerId, productId)) {
            throw new IllegalStateException("a prior paid purchase is required");
        }
        if (text == null || text.isBlank() || text.length() > MAX_REVIEW_LENGTH
            || rating < 1 || rating > 5) {
            throw new IllegalArgumentException("review text or rating is invalid");
        }
        Review review = new Review(
            UUID.randomUUID(), customerId, productId, text.trim(), rating, ReviewStatus.PENDING);
        reviewRepository.saveReview(review);
        return review;
    }

    @Override
    public void rateProduct(UUID session, UUID productId, int score) {
        UUID customerId = authService.requireAuthenticatedCustomer(session).getId();
        requireActiveProduct(productId);
        if (score < 1 || score > 5) {
            throw new IllegalArgumentException("rating must be between 1 and 5");
        }
        if (!orderRepository.hasPaidPurchase(customerId, productId)) {
            throw new IllegalStateException("a prior paid purchase is required");
        }
        reviewRepository.upsertRating(productId, customerId, score);
    }

    @Override
    public void approveReview(String managerKey, UUID reviewId) {
        managerAuthorizer.requireManagerId(managerKey);
        Review review = reviewRepository.findReviewById(reviewId)
            .orElseThrow(() -> new IllegalArgumentException("review not found"));
        Review approved = new Review(
            review.id(), review.customerId(), review.productId(),
            review.text(), review.rating(), ReviewStatus.APPROVED);
        reviewRepository.saveReview(approved);
        reviewRepository.upsertRating(review.productId(), review.customerId(), review.rating());
    }

    @Override
    public List<ReviewView> approvedReviews(UUID productId) {
        return reviewRepository.findApprovedViewsByProductId(productId);
    }

    @Override
    public double averageRating(UUID productId) {
        return reviewRepository.averageRating(productId);
    }

    private void requireActiveProduct(UUID productId) {
        productRepository.findById(productId)
            .filter(Product::isActive)
            .orElseThrow(() -> new IllegalArgumentException("product unavailable"));
    }
}
