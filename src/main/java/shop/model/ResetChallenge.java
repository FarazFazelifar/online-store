package shop.model;

import java.util.UUID;

public record ResetChallenge(UUID id, String destination, String demoCode) {}
