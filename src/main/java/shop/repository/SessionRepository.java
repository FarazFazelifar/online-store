package shop.repository;

import java.util.Optional;
import java.util.UUID;

public interface SessionRepository {
    void saveSession(UUID sessionToken, UUID customerId);
    Optional<UUID> findCustomerIdBySession(UUID sessionToken);
    boolean removeSession(UUID sessionToken);

    void saveResetChallenge(UUID challengeId, ResetState state);
    Optional<ResetState> findResetChallenge(UUID challengeId);
    void removeResetChallenge(UUID challengeId);

    void saveLatestResetToken(UUID customerId, UUID resetToken);
    Optional<UUID> findCustomerIdByResetToken(UUID resetToken);
    void removeResetTokenForCustomer(UUID customerId);
}
