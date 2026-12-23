package shop.service;

import java.util.UUID;
import shop.model.Customer;
import shop.model.ResetChallenge;

public interface AuthService {
    Customer register(String name, String email, String mobile, char[] password);
    Customer login(String contact, char[] password);
    UUID loginSession(String contact, char[] password);
    void logout(UUID session);
    Customer requireAuthenticatedCustomer(UUID session);
    ResetChallenge requestPasswordReset(String contact);
    UUID verifyPasswordResetContact(UUID challengeId, String code);
    void resetPassword(UUID resetToken, char[] newPassword);
}
