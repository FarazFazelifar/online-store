package shop.service;

import java.util.UUID;
import shop.model.Cart;

public interface CartService {
    Cart cart(UUID session);
    void addToCart(UUID session, UUID productId, int quantity);
    void setCartQuantity(UUID session, UUID productId, int quantity);
    void removeFromCart(UUID session, UUID productId);
    void emptyCart(UUID session);
}
