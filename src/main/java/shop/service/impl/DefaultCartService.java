package shop.service.impl;

import java.util.UUID;
import shop.model.Cart;
import shop.model.Customer;
import shop.model.Product;
import shop.repository.CartRepository;
import shop.repository.ProductRepository;
import shop.service.AuthService;
import shop.service.CartService;

public final class DefaultCartService implements CartService {
    private final AuthService authService;
    private final CartRepository cartRepository;
    private final ProductRepository productRepository;

    public DefaultCartService(
        AuthService authService,
        CartRepository cartRepository,
        ProductRepository productRepository
    ) {
        this.authService = authService;
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
    }

    @Override
    public Cart cart(UUID session) {
        return requireCart(session).snapshot();
    }

    @Override
    public void addToCart(UUID session, UUID productId, int quantity) {
        Product product = requireActiveProduct(productId);
        Cart cart = requireCart(session);
        cart.add(product, quantity);
        cartRepository.save(cart);
    }

    @Override
    public void setCartQuantity(UUID session, UUID productId, int quantity) {
        Product product = requireActiveProduct(productId);
        Cart cart = requireCart(session);
        cart.setQuantity(product, quantity);
        cartRepository.save(cart);
    }

    @Override
    public void removeFromCart(UUID session, UUID productId) {
        Cart cart = requireCart(session);
        if (!cart.remove(productId)) {
            throw new IllegalArgumentException("cart item not found");
        }
        cartRepository.save(cart);
    }

    @Override
    public void emptyCart(UUID session) {
        Cart cart = requireCart(session);
        cart.clear();
        cartRepository.save(cart);
    }

    private Cart requireCart(UUID session) {
        Customer customer = authService.requireAuthenticatedCustomer(session);
        return cartRepository.findByCustomerId(customer.getId())
            .orElseThrow(() -> new IllegalArgumentException("customer not found"));
    }

    private Product requireActiveProduct(UUID productId) {
        return productRepository.findById(productId)
            .filter(Product::isActive)
            .orElseThrow(() -> new IllegalArgumentException("product unavailable"));
    }
}
