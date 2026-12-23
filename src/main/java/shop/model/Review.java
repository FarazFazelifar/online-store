package shop.model;

import java.util.UUID;

public record Review(
    UUID id,
    UUID customerId,
    UUID productId,
    String text,
    int rating,
    ReviewStatus status
) {}
