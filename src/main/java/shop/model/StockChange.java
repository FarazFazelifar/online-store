package shop.model;

import java.time.Instant;
import java.util.UUID;

public record StockChange(UUID productId, int delta, UUID managerId, Instant changedAt) {}
