package shop.repository.memory;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import shop.model.Customer;
import shop.repository.CustomerRepository;

public final class InMemoryCustomerRepository implements CustomerRepository {
    private final Map<UUID, Customer> customers = new LinkedHashMap<>();
    private final Map<String, UUID> contactIndex = new HashMap<>();
    private final Map<UUID, String> credentialHashes = new HashMap<>();

    @Override
    public void save(Customer customer) {
        customers.put(customer.getId(), customer);
    }

    @Override
    public Optional<Customer> findById(UUID id) {
        return Optional.ofNullable(customers.get(id));
    }

    @Override
    public Optional<UUID> findIdByContactKey(String contactKey) {
        return Optional.ofNullable(contactIndex.get(contactKey));
    }

    @Override
    public void indexContactKey(String contactKey, UUID customerId) {
        contactIndex.put(contactKey, customerId);
    }

    @Override
    public void removeContactKey(String contactKey) {
        contactIndex.remove(contactKey);
    }

    @Override
    public void saveCredentialHash(UUID customerId, String hash) {
        credentialHashes.put(customerId, hash);
    }

    @Override
    public Optional<String> findCredentialHash(UUID customerId) {
        return Optional.ofNullable(credentialHashes.get(customerId));
    }
}
