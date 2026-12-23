package shop.model;

import java.util.UUID;

public record ReviewView(UUID productId, String text, int rating) {}
