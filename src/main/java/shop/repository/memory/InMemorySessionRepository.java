package shop.repository.memory;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import shop.repository.ResetState;
import shop.repository.SessionRepository;

public final class InMemorySessionRepository implements SessionRepository {
    private final Map<UUID, UUID> sessions = new HashMap<>();
    private final Map<UUID, ResetState> resetChallenges = new HashMap<>();
    private final Map<UUID, UUID> latestResetTokens = new HashMap<>();

    @Override
    public void saveSession(UUID sessionToken, UUID customerId) {
        sessions.put(sessionToken, customerId);
    }

    @Override
    public Optional<UUID> findCustomerIdBySession(UUID sessionToken) {
        return Optional.ofNullable(sessions.get(sessionToken));
    }

    @Override
    public boolean removeSession(UUID sessionToken) {
        return sessions.remove(sessionToken) != null;
    }

    @Override
    public void saveResetChallenge(UUID challengeId, ResetState state) {
        resetChallenges.put(challengeId, state);
    }

    @Override
    public Optional<ResetState> findResetChallenge(UUID challengeId) {
        return Optional.ofNullable(resetChallenges.get(challengeId));
    }

    @Override
    public void removeResetChallenge(UUID challengeId) {
        resetChallenges.remove(challengeId);
    }

    @Override
    public void saveLatestResetToken(UUID customerId, UUID resetToken) {
        latestResetTokens.put(customerId, resetToken);
    }

    @Override
    public Optional<UUID> findCustomerIdByResetToken(UUID resetToken) {
        return latestResetTokens.entrySet()
            .stream()
            .filter(entry -> entry.getValue().equals(resetToken))
            .map(Map.Entry::getKey)
            .findFirst();
    }

    @Override
    public void removeResetTokenForCustomer(UUID customerId) {
        latestResetTokens.remove(customerId);
    }
}
