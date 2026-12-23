package shop.service;

import java.util.UUID;

public interface ReviewModerationService {
    void approveReview(String managerKey, UUID reviewId);
}
