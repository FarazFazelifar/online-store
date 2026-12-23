package shop.repository;

import java.util.Optional;
import java.util.UUID;
import shop.model.Cart;

public interface CartRepository {
    void save(Cart cart);
    Optional<Cart> findByCustomerId(UUID customerId);
}
