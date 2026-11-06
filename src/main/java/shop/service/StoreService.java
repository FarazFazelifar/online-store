package shop.service;

import shop.model.Model.*;
import java.security.*;
import java.time.Instant;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

public final class StoreService {
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_SEARCH_TERM_LENGTH = 100;
    private static final int MAX_REVIEW_LENGTH = 1_000;
    private static final int PASSWORD_HASH_ITERATIONS = 210_000;
    private static final long RESET_CHALLENGE_TTL_SECONDS = 600;

    private final Map<UUID, Customer> customers = new LinkedHashMap<>();
    private final Map<String, UUID> contactIndex = new HashMap<>();
    private final Map<UUID, String> credentialHashes = new HashMap<>();
    private final Map<UUID, Product> products = new LinkedHashMap<>();
    private final Map<UUID, Cart> carts = new HashMap<>();
    private final Map<UUID, Order> orders = new LinkedHashMap<>();
    private final Set<String> managers;
    private final SecureRandom random = new SecureRandom();
    private final Map<UUID, UUID> sessions = new HashMap<>();
    private final Map<UUID, List<StockChange>> stockHistory = new HashMap<>();
    private final Map<UUID, Review> reviews = new LinkedHashMap<>();
    private final Map<UUID, UUID> latestResetTokens = new HashMap<>();
    private final Map<UUID, Category> categories = new LinkedHashMap<>();
    private final Map<String, UUID> managerIds = new HashMap<>();
    private final Map<UUID, ResetState> resetChallenges = new HashMap<>();
    private final Set<String> usedGatewayReferences = new HashSet<>();
    private final byte[] gatewaySigningKey = new byte[32];

    private record ResetState(UUID customerId, String destination, String code, Instant expiresAt) {
    }

    public StoreService(Set<String> managerKeys) {
        managers = new HashSet<>(managerKeys);
        managerKeys.forEach(key -> managerIds.put(key, UUID.randomUUID()));
        random.nextBytes(gatewaySigningKey);
    }

    public Customer register(String name, String email, String mobile, char[] password) {
        Contact contact = new Contact(email, mobile);
        if (password == null || password.length < MIN_PASSWORD_LENGTH)
            throw new IllegalArgumentException("password must have at least 8 characters");
        for (String key : contactKeys(contact))
            if (contactIndex.containsKey(key))
                throw new IllegalArgumentException("contact already registered");
        Customer customer = new Customer(name, contact);
        customers.put(customer.id, customer);
        credentialHashes.put(customer.id, hash(password));
        for (String key : contactKeys(contact)) contactIndex.put(key, customer.id);
        carts.put(customer.id, new Cart(customer.id));
        return customer.snapshot();
    }

    public Customer login(String contact, char[] password) {
        String value = contact.trim();
        String key = value.startsWith("e:") || value.startsWith("m:")
            ? value.toLowerCase(Locale.ROOT)
            : value.contains("@") ? "e:" + value.toLowerCase(Locale.ROOT)
                                  : "m:" + value;
        UUID id = contactIndex.get(key);
        Customer customer = id == null ? null : customers.get(id);
        if (customer == null || !verify(password, credentialHashes.get(customer.id)))
            throw new IllegalArgumentException("invalid credentials");
        return customer.snapshot();
    }

    public void addManager(String managerKey) {
        managers.add(managerKey);
        managerIds.computeIfAbsent(managerKey, k -> UUID.randomUUID());
    }
    public Product createProduct(String managerKey, String name, String description,
        long priceMinor, int stock, String category) {
        requireManager(managerKey);
        requireCategoryName(category);
        Product product = new Product(name, description, priceMinor, stock, category);
        products.put(product.id, product);
        return product.snapshot();
    }
    public Product createProduct(String managerKey, String name, String description,
        long priceMinor, int stock, String category, String brand) {
        requireManager(managerKey);
        requireCategoryName(category);
        Product product = new Product(name, description, priceMinor, stock, category, brand);
        products.put(product.id, product);
        return product.snapshot();
    }
    public Product createProduct(String managerKey, String name, String description,
        long priceMinor, int stock, String category, List<String> imageUrls) {
        requireManager(managerKey);
        requireCategoryName(category);
        Product product = new Product(
            name, description, priceMinor, stock, category, "", imageUrls);
        products.put(product.id, product);
        return product.snapshot();
    }
    public List<Product> products() {
        return products.values().stream().filter(p -> p.active).map(Product::snapshot).toList();
    }
    public List<Product> searchProducts(String term) {
        String query = Objects.requireNonNull(term).trim().toLowerCase(Locale.ROOT);
        if (query.length() > MAX_SEARCH_TERM_LENGTH)
            throw new IllegalArgumentException("search term exceeds 100 characters");
        return products()
            .stream()
            .filter(p
                -> (p.name + " " + p.description + " " + p.category)
                    .toLowerCase(Locale.ROOT)
                    .contains(query))
            .toList();
    }
    public Product changeStock(String managerKey, UUID productId, int delta) {
        requireManager(managerKey);
        if (delta == 0)
            throw new IllegalArgumentException("stock change must be nonzero");
        Product product = requireProduct(productId);
        product.changeStock(delta);
        stockHistory.computeIfAbsent(productId, k -> new ArrayList<>())
            .add(new StockChange(
                productId, delta, managerIds.get(managerKey), java.time.Instant.now()));
        return product.snapshot();
    }
    public void changeStock(String managerKey, UUID productId, int delta, UUID managerId) {
        requireManager(managerKey);
        if (delta == 0)
            throw new IllegalArgumentException("stock change must be nonzero");
        Product product = requireProduct(productId);
        product.changeStock(delta);
        stockHistory.computeIfAbsent(productId, k -> new ArrayList<>())
            .add(new StockChange(
                productId, delta, Objects.requireNonNull(managerId), java.time.Instant.now()));
    }
    public Cart cart(UUID session) {
        return requireCart(session).snapshot();
    }
    public void addToCart(UUID session, UUID productId, int quantity) {
        Product product = requireProduct(productId);
        requireCart(session).add(product, quantity);
    }
    public Order checkout(UUID session, Address shippingAddress) {
        Customer customer = requireSession(session);
        if (!customer.addresses.contains(shippingAddress))
            throw new IllegalArgumentException("shipping address is not owned by customer");
        Cart cart = carts.get(customer.id);
        if (cart.quantities.isEmpty())
            throw new IllegalStateException("cart is empty");
        List<OrderLine> lines = new ArrayList<>();
        for (var entry : cart.quantities.entrySet()) {
            Product product = requireProduct(entry.getKey());
            if (!product.canPurchase(entry.getValue()))
                throw new IllegalStateException("product unavailable or stock changed");
            lines.add(
                new OrderLine(product.id, product.name, entry.getValue(), product.priceMinor));
        }
        long total = cart.total(products);
        Order order = new Order(customer.id, lines, shippingAddress, total);
        for (OrderLine line : lines) requireProduct(line.productId()).changeStock(-line.quantity());
        orders.put(order.id, order);
        cart.quantities.clear();
        return order.snapshot();
    }
    public GatewayResult simulateGatewayResult(UUID session, UUID orderId, PaymentStatus result) {
        UUID customerId = requireSession(session).id;
        Order order = orders.get(orderId);
        if (order == null || !order.customerId.equals(customerId))
            throw new IllegalArgumentException("order not found");
        String reference = UUID.randomUUID().toString();
        return new GatewayResult(order.id, order.totalMinor, Objects.requireNonNull(result),
            reference, sign(order.id, order.totalMinor, result, reference));
    }

    public void recordVerifiedPayment(UUID session, GatewayResult result) {
        UUID customerId = requireSession(session).id;
        Objects.requireNonNull(result);
        Order order = orders.get(result.orderId());
        if (order == null || !order.customerId.equals(customerId))
            throw new IllegalArgumentException("order not found");
        String expected =
            sign(result.orderId(), result.amountMinor(), result.status(), result.reference());
        if (!MessageDigest.isEqual(expected.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                result.signature().getBytes(java.nio.charset.StandardCharsets.UTF_8)))
            throw new SecurityException("gateway result verification failed");
        if (!usedGatewayReferences.add(result.reference()))
            throw new IllegalStateException("gateway result already used");
        order.recordPayment(result.status(), result.amountMinor());
    }

    public void payDemo(UUID session, UUID orderId, PaymentStatus simulatedResult) {
        recordVerifiedPayment(session, simulateGatewayResult(session, orderId, simulatedResult));
    }
    public List<Order> orders(UUID session) {
        UUID customerId = requireSession(session).id;
        return orders.values()
            .stream()
            .filter(o -> o.customerId.equals(customerId))
            .map(Order::snapshot)
            .toList();
    }
    public void disableProduct(String managerKey, UUID productId) {
        requireManager(managerKey);
        requireProduct(productId).active = false;
    }
    public Customer viewProfile(UUID session) {
        return requireSession(session).snapshot();
    }
    public Customer updateProfile(UUID session, String name, String email, String mobile) {
        Customer customer = requireSession(session);
        UUID customerId = customer.id;
        Contact updated = new Contact(email, mobile);
        String updatedName = Objects.requireNonNull(name).trim();
        if (updatedName.isEmpty())
            throw new IllegalArgumentException("name is required");
        for (String key : contactKeys(updated)) {
            UUID owner = contactIndex.get(key);
            if (owner != null && !owner.equals(customerId))
                throw new IllegalArgumentException("contact already registered");
        }
        for (String key : contactKeys(customer.contact)) contactIndex.remove(key);
        customer.name = updatedName;
        customer.contact = updated;
        for (String key : contactKeys(updated)) contactIndex.put(key, customerId);
        return customer.snapshot();
    }
    public Address addAddress(UUID session, Address address) {
        Customer c = requireSession(session);
        c.addAddress(address);
        return address;
    }
    public Address updateAddress(UUID session, Address oldAddress, Address updated) {
        Customer c = requireSession(session);
        int i = c.addresses.indexOf(oldAddress);
        if (i < 0)
            throw new IllegalArgumentException("address not owned by customer");
        c.addresses.set(i, updated);
        if (Objects.equals(c.defaultAddress, oldAddress))
            c.defaultAddress = updated;
        return updated;
    }
    public void deleteAddress(UUID session, Address address) {
        Customer c = requireSession(session);
        if (!c.addresses.remove(address))
            throw new IllegalArgumentException("address not owned by customer");
        if (Objects.equals(c.defaultAddress, address))
            c.defaultAddress = null;
    }
    public void selectDefaultAddress(UUID session, Address address) {
        requireSession(session).selectDefaultAddress(address);
    }
    public UUID loginSession(String contact, char[] password) {
        Customer c = login(contact, password);
        UUID token = UUID.randomUUID();
        sessions.put(token, c.id);
        return token;
    }
    public void logout(UUID session) {
        if (sessions.remove(session) == null)
            throw new IllegalArgumentException("session not found");
    }
    public ResetChallenge requestPasswordReset(String contact) {
        Customer c = loginContactOwner(contact);
        String destination = contact.trim();
        String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        UUID id = UUID.randomUUID();
        resetChallenges.put(id,
            new ResetState(
                c.id, destination, code, Instant.now().plusSeconds(RESET_CHALLENGE_TTL_SECONDS)));
        return new ResetChallenge(id, destination, code);
    }
    public UUID verifyPasswordResetContact(UUID challengeId, String code) {
        ResetState state = resetChallenges.get(challengeId);
        if (state == null || !Instant.now().isBefore(state.expiresAt()) || code == null
            || !MessageDigest.isEqual(
                state.code().getBytes(java.nio.charset.StandardCharsets.UTF_8),
                code.trim().getBytes(java.nio.charset.StandardCharsets.UTF_8)))
            throw new IllegalArgumentException("invalid contact verification code");
        resetChallenges.remove(challengeId);
        UUID token = UUID.randomUUID();
        latestResetTokens.put(state.customerId(), token);
        return token;
    }
    public void resetPassword(UUID token, char[] newPassword) {
        if (newPassword == null || newPassword.length < MIN_PASSWORD_LENGTH)
            throw new IllegalArgumentException("password must have at least 8 characters");
        UUID customerId =
            latestResetTokens.entrySet()
                .stream()
                .filter(e -> e.getValue().equals(token))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("invalid reset token"));
        credentialHashes.put(customerId, hash(newPassword));
        latestResetTokens.remove(customerId);
    }
    public List<Category> categories() {
        return categories.values().stream().filter(c -> c.active).map(Category::snapshot).toList();
    }
    public Category createCategory(String managerKey, String name) {
        requireManager(managerKey);
        Category c = new Category(name);
        categories.put(c.id, c);
        return c.snapshot();
    }
    public List<Product> productsInCategory(UUID categoryId) {
        Category c = categories.get(categoryId);
        if (c == null || !c.active)
            throw new IllegalArgumentException("category unavailable");
        return products().stream().filter(p -> p.category.equalsIgnoreCase(c.name)).toList();
    }
    public List<Product> filterProducts(
        String category, String brand, long minPrice, long maxPrice, int minRating) {
        return filterProducts(category, brand, minPrice, maxPrice, minRating, false);
    }
    public List<Product> filterProducts(
        String category, String brand, long minPrice, long maxPrice, int minRating,
        boolean availableOnly) {
        if (minPrice < 0 || maxPrice < minPrice
            || (minRating != -1 && (minRating < 1 || minRating > 5)))
            throw new IllegalArgumentException("invalid filters");
        return products()
            .stream()
            .filter(p
                -> (category == null || p.category.equalsIgnoreCase(category))
                    && p.priceMinor >= minPrice && p.priceMinor <= maxPrice
                    && (!availableOnly || p.stock > 0)
                    && (brand == null || brand.isBlank() || p.brand.equalsIgnoreCase(brand))
                    && (minRating == -1 || averageRating(p.id) >= minRating))
            .toList();
    }
    public List<Product> sortProducts(SortOption option) {
        Comparator<Product> comparator = switch (Objects.requireNonNull(option)) {
            case PRICE_ASC -> Comparator.comparingLong(p -> p.priceMinor);
            case PRICE_DESC -> Comparator.comparingLong((Product p) -> p.priceMinor).reversed();
            case NEWEST -> Comparator.comparing((Product p) -> p.createdAt).reversed();
            case POPULARITY ->
                Comparator
                    .<Product>comparingLong(p
                        -> orders.values()
                            .stream()
                            .flatMap(o -> o.lines.stream())
                            .filter(l -> l.productId().equals(p.id))
                            .mapToLong(OrderLine::quantity)
                            .sum())
                    .reversed();
            case RATING -> Comparator.<Product>comparingDouble(p -> averageRating(p.id)).reversed();
        };
        return products().stream().sorted(comparator).toList();
    }
    public Product productDetails(UUID id) {
        return requireProduct(id).snapshot();
    }
    public void setCartQuantity(UUID session, UUID productId, int quantity) {
        requireCart(session).setQuantity(requireProduct(productId), quantity);
    }
    public void removeFromCart(UUID session, UUID productId) {
        if (requireCart(session).quantities.remove(productId) == null)
            throw new IllegalArgumentException("cart item not found");
    }
    public void emptyCart(UUID session) {
        requireCart(session).quantities.clear();
    }
    public Order orderDetails(UUID session, UUID orderId) {
        UUID customerId = requireSession(session).id;
        Order o = orders.get(orderId);
        if (o == null || !o.customerId.equals(customerId))
            throw new IllegalArgumentException("order not found");
        return o.snapshot();
    }
    public List<Order> managerOrders(String managerKey, OrderStatus status) {
        requireManager(managerKey);
        return orders.values()
            .stream()
            .filter(o -> status == null || o.status == status)
            .map(Order::snapshot)
            .toList();
    }
    public Product editProduct(String managerKey, UUID id, String name, String description,
        long price, int stock, String category) {
        requireManager(managerKey);
        return editProduct(managerKey, id, name, description, price, stock, category,
            requireProduct(id).imageUrls);
    }
    public Product editProduct(String managerKey, UUID id, String name, String description,
        long price, int stock, String category, List<String> imageUrls) {
        requireManager(managerKey);
        Product p = requireProduct(id);
        requireCategoryName(category);
        Product validated = new Product(
            name, description, price, stock, category, p.brand, imageUrls);
        p.name = validated.name;
        p.description = validated.description;
        p.priceMinor = price;
        p.stock = stock;
        p.category = validated.category;
        p.imageUrls.clear();
        p.imageUrls.addAll(validated.imageUrls);
        return p.snapshot();
    }
    public Map<UUID, Integer> stockLevels(String managerKey) {
        requireManager(managerKey);
        Map<UUID, Integer> result = new LinkedHashMap<>();
        products.values().forEach(p -> result.put(p.id, p.stock));
        return Map.copyOf(result);
    }
    public List<StockChange> stockHistory(String managerKey, UUID productId) {
        requireManager(managerKey);
        if (!products.containsKey(productId))
            throw new IllegalArgumentException("product not found");
        return List.copyOf(stockHistory.getOrDefault(productId, List.of()));
    }
    public Review submitReview(UUID session, UUID productId, String text, int rating) {
        UUID customerId = requireSession(session).id;
        requireProduct(productId);
        if (reviews.values().stream().anyMatch(
                r -> r.customerId().equals(customerId) && r.productId().equals(productId)))
            throw new IllegalStateException("review already submitted for this product");
        boolean purchased =
            orders.values()
                .stream()
                .filter(o -> o.customerId.equals(customerId) && o.status == OrderStatus.PAID)
                .flatMap(o -> o.lines.stream())
                .anyMatch(l -> l.productId().equals(productId));
        if (!purchased)
            throw new IllegalStateException("a prior paid purchase is required");
        if (text == null || text.isBlank() || text.length() > MAX_REVIEW_LENGTH || rating < 1
            || rating > 5)
            throw new IllegalArgumentException("review text or rating is invalid");
        Review r = new Review(
            UUID.randomUUID(), customerId, productId, text.trim(), rating, ReviewStatus.PENDING);
        reviews.put(r.id(), r);
        return r;
    }
    public void approveReview(String managerKey, UUID reviewId) {
        requireManager(managerKey);
        Review r = reviews.get(reviewId);
        if (r == null)
            throw new IllegalArgumentException("review not found");
        reviews.put(reviewId,
            new Review(r.id(), r.customerId(), r.productId(), r.text(), r.rating(),
                ReviewStatus.APPROVED));
    }
    public List<ReviewView> approvedReviews(UUID productId) {
        return reviews.values()
            .stream()
            .filter(r -> r.productId().equals(productId) && r.status() == ReviewStatus.APPROVED)
            .map(r -> new ReviewView(r.productId(), r.text(), r.rating()))
            .toList();
    }
    public double averageRating(UUID productId) {
        return approvedReviews(productId).stream().mapToInt(ReviewView::rating).average().orElse(0);
    }
    private void requireCategoryName(String name) {
        if (name == null || categories.values().stream()
                .noneMatch(c -> c.active && c.name.equalsIgnoreCase(name.trim())))
            throw new IllegalArgumentException("category unavailable");
    }
    private Customer loginContactOwner(String contact) {
        String value = contact.trim();
        String key = value.contains("@") ? "e:" + value.toLowerCase(Locale.ROOT) : "m:" + value;
        UUID id = contactIndex.get(key);
        if (id == null)
            throw new IllegalArgumentException("registered contact required");
        return requireCustomer(id);
    }
    private Customer requireCustomer(UUID id) {
        Customer c = customers.get(id);
        if (c == null)
            throw new IllegalArgumentException("customer not found");
        return c;
    }
    private Customer requireSession(UUID session) {
        UUID customerId = sessions.get(session);
        if (customerId == null)
            throw new IllegalArgumentException("authenticated session required");
        return requireCustomer(customerId);
    }

    private List<String> contactKeys(Contact contact) {
        List<String> keys = new ArrayList<>();
        if (!contact.email().isEmpty())
            keys.add("e:" + contact.email().toLowerCase(Locale.ROOT));
        if (!contact.mobile().isEmpty())
            keys.add("m:" + contact.mobile());
        return keys;
    }
    private void requireManager(String key) {
        if (!managers.contains(key))
            throw new SecurityException("manager authorization required");
    }
    private Cart requireCart(UUID session) {
        Cart cart = carts.get(requireSession(session).id);
        if (cart == null)
            throw new IllegalArgumentException("customer not found");
        return cart;
    }
    private Product requireProduct(UUID id) {
        Product product = products.get(id);
        if (product == null || !product.active)
            throw new IllegalArgumentException("product unavailable");
        return product;
    }
    private String sign(UUID orderId, long amount, PaymentStatus status, String reference) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(gatewaySigningKey, "HmacSHA256"));
            String payload = orderId + ":" + amount + ":" + status + ":" + reference;
            return Base64.getEncoder().encodeToString(
                mac.doFinal(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
    private String hash(char[] password) {
        byte[] salt = new byte[16];
        random.nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt) + ":"
            + Base64.getEncoder().encodeToString(derive(password, salt));
    }
    private boolean verify(char[] password, String stored) {
        if (password == null)
            return false;
        String[] parts = stored.split(":", 2);
        if (parts.length != 2)
            return false;
        byte[] salt = Base64.getDecoder().decode(parts[0]);
        byte[] expected = Base64.getDecoder().decode(parts[1]);
        return MessageDigest.isEqual(expected, derive(password, salt));
    }
    private byte[] derive(char[] password, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, PASSWORD_HASH_ITERATIONS, 256);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec)
                .getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        } finally {
            spec.clearPassword();
        }
    }
}
