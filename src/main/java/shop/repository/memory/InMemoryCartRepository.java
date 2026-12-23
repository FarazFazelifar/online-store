package shop.repository.memory;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import shop.model.Cart;
import shop.repository.CartRepository;

public final class InMemoryCartRepository implements CartRepository {
    private final Map<UUID, Cart> carts = new HashMap<>();

    @Override
    public void save(Cart cart) {
        carts.put(cart.getCustomerId(), cart);
    }

    @Override
    public Optional<Cart> findByCustomerId(UUID customerId) {
        return Optional.ofNullable(carts.get(customerId));
    }
}
