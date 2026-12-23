package shop.repository;

import java.util.Optional;
import java.util.UUID;
import shop.model.Customer;

public interface CustomerRepository {
    void save(Customer customer);
    Optional<Customer> findById(UUID id);
    Optional<UUID> findIdByContactKey(String contactKey);
    void indexContactKey(String contactKey, UUID customerId);
    void removeContactKey(String contactKey);
    void saveCredentialHash(UUID customerId, String hash);
    Optional<String> findCredentialHash(UUID customerId);
}
