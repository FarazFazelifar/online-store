package shop.repository;

import java.time.Instant;
import java.util.UUID;

public record ResetState(UUID customerId, String destination, String code, Instant expiresAt) {}
