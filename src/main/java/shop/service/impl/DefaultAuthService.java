package shop.service.impl;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import shop.model.Cart;
import shop.model.Contact;
import shop.model.Customer;
import shop.model.ResetChallenge;
import shop.repository.CartRepository;
import shop.repository.CustomerRepository;
import shop.repository.ResetState;
import shop.repository.SessionRepository;
import shop.security.PasswordHasher;
import shop.service.AuthService;

public final class DefaultAuthService implements AuthService {
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final long RESET_CHALLENGE_TTL_SECONDS = 600;

    private final CustomerRepository customerRepository;
    private final SessionRepository sessionRepository;
    private final CartRepository cartRepository;
    private final PasswordHasher passwordHasher;
    private final SecureRandom random;

    public DefaultAuthService(
        CustomerRepository customerRepository,
        SessionRepository sessionRepository,
        CartRepository cartRepository,
        PasswordHasher passwordHasher,
        SecureRandom random
    ) {
        this.customerRepository = customerRepository;
        this.sessionRepository = sessionRepository;
        this.cartRepository = cartRepository;
        this.passwordHasher = passwordHasher;
        this.random = random;
    }

    @Override
    public Customer register(String name, String email, String mobile, char[] password) {
        Contact contact = new Contact(email, mobile);
        validatePassword(password);
        for (String key : contact.lookupKeys()) {
            if (customerRepository.findIdByContactKey(key).isPresent()) {
                throw new IllegalArgumentException("contact already registered");
            }
        }
        Customer customer = new Customer(name, contact);
        customerRepository.save(customer);
        customerRepository.saveCredentialHash(customer.getId(), passwordHasher.hash(password));
        for (String key : contact.lookupKeys()) {
            customerRepository.indexContactKey(key, customer.getId());
        }
        cartRepository.save(new Cart(customer.getId()));
        return customer.snapshot();
    }

    @Override
    public Customer login(String contact, char[] password) {
        String key = Contact.normalizeLookupKey(contact);
        Customer customer = customerRepository.findIdByContactKey(key)
            .flatMap(customerRepository::findById)
            .orElse(null);
        if (customer == null) {
            throw new IllegalArgumentException("invalid credentials");
        }
        String storedHash = customerRepository.findCredentialHash(customer.getId()).orElse(null);
        if (!passwordHasher.verify(password, storedHash)) {
            throw new IllegalArgumentException("invalid credentials");
        }
        return customer.snapshot();
    }

    @Override
    public UUID loginSession(String contact, char[] password) {
        Customer customer = login(contact, password);
        UUID token = UUID.randomUUID();
        sessionRepository.saveSession(token, customer.getId());
        return token;
    }

    @Override
    public void logout(UUID session) {
        if (!sessionRepository.removeSession(session)) {
            throw new IllegalArgumentException("session not found");
        }
    }

    @Override
    public Customer requireAuthenticatedCustomer(UUID session) {
        UUID customerId = sessionRepository.findCustomerIdBySession(session)
            .orElseThrow(() -> new IllegalArgumentException("authenticated session required"));
        return customerRepository.findById(customerId)
            .orElseThrow(() -> new IllegalArgumentException("customer not found"));
    }

    @Override
    public ResetChallenge requestPasswordReset(String contact) {
        String key = Contact.normalizeLookupKey(contact);
        UUID customerId = customerRepository.findIdByContactKey(key)
            .orElseThrow(() -> new IllegalArgumentException("registered contact required"));
        customerRepository.findById(customerId)
            .orElseThrow(() -> new IllegalArgumentException("customer not found"));
        String destination = contact.trim();
        String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        UUID challengeId = UUID.randomUUID();
        sessionRepository.saveResetChallenge(
            challengeId,
            new ResetState(
                customerId, destination, code,
                Instant.now().plusSeconds(RESET_CHALLENGE_TTL_SECONDS)));
        return new ResetChallenge(challengeId, destination, code);
    }

    @Override
    public UUID verifyPasswordResetContact(UUID challengeId, String code) {
        ResetState state = sessionRepository.findResetChallenge(challengeId).orElse(null);
        if (state == null || !Instant.now().isBefore(state.expiresAt()) || code == null
            || !MessageDigest.isEqual(
                state.code().getBytes(StandardCharsets.UTF_8),
                code.trim().getBytes(StandardCharsets.UTF_8))) {
            throw new IllegalArgumentException("invalid contact verification code");
        }
        sessionRepository.removeResetChallenge(challengeId);
        UUID token = UUID.randomUUID();
        sessionRepository.saveLatestResetToken(state.customerId(), token);
        return token;
    }

    @Override
    public void resetPassword(UUID resetToken, char[] newPassword) {
        validatePassword(newPassword);
        UUID customerId = sessionRepository.findCustomerIdByResetToken(resetToken)
            .orElseThrow(() -> new IllegalArgumentException("invalid reset token"));
        customerRepository.saveCredentialHash(customerId, passwordHasher.hash(newPassword));
        sessionRepository.removeResetTokenForCustomer(customerId);
    }

    private void validatePassword(char[] password) {
        if (password == null || password.length < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("password must have at least 8 characters");
        }
    }
}
