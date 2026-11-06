package shop.model;

import java.util.*;

public final class Model {
    private Model() {}

    public enum OrderStatus { UNPAID, PAID }
    public enum PaymentStatus { SUCCESS, FAILED }

    public record ResetChallenge(UUID id, String destination, String demoCode) {}
    public record GatewayResult(
        UUID orderId, long amountMinor, PaymentStatus status, String reference, String signature) {}

    public record Contact(String email, String mobile) {
        public Contact {
            email = clean(email);
            mobile = clean(mobile);
            if (!email.isEmpty() && !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
                throw new IllegalArgumentException("email format is invalid");
            }
            if (email.isEmpty() && mobile.isEmpty()) {
                throw new IllegalArgumentException("email or mobile required");
            }
        }
        public String key() {
            return !email.isEmpty() ? "e:" + email.toLowerCase(Locale.ROOT) : "m:" + mobile;
        }
    }

    public record Address(String title, String recipient, String phone, String country, String city,
        String street, String postalCode) {
        public Address {
            for (String value : List.of(
                    title, recipient, phone, country, city, street, postalCode)) {
                if (clean(value).isEmpty()) {
                    throw new IllegalArgumentException("address fields are required");
                }
            }
        }
    }

    public static final class Customer {
        public final UUID id;
        public String name;
        public Contact contact;
        public final List<Address> addresses = new ArrayList<>();
        public Address defaultAddress;
        public Customer(String name, Contact contact) {
            id = UUID.randomUUID();
            this.name = required(name, "name");
            this.contact = Objects.requireNonNull(contact);
        }
        private Customer(Customer source) {
            id = source.id;
            name = source.name;
            contact = source.contact;
            addresses.addAll(source.addresses);
            defaultAddress = source.defaultAddress;
        }
        public void addAddress(Address address) {
            addresses.add(Objects.requireNonNull(address));
        }
        public Customer snapshot() {
            return new Customer(this);
        }
        public void selectDefaultAddress(Address address) {
            if (!addresses.contains(address)) {
                throw new IllegalArgumentException("address is not owned by customer");
            }
            defaultAddress = address;
        }
    }

    public static final class Product {
        public final UUID id;
        public String name;
        public String description;
        public long priceMinor;
        public int stock;
        public String category;
        public String brand = "";
        public final List<String> imageUrls = new ArrayList<>();
        public final java.time.Instant createdAt;
        public boolean active = true;
        public Product(
            String name, String description, long priceMinor, int stock, String category) {
            this(name, description, priceMinor, stock, category, "");
        }
        public Product(String name, String description, long priceMinor, int stock, String category,
            String brand) {
            this(name, description, priceMinor, stock, category, brand, List.of());
        }
        public Product(String name, String description, long priceMinor, int stock, String category,
            String brand, List<String> imageUrls) {
            id = UUID.randomUUID();
            createdAt = java.time.Instant.now();
            this.name = required(name, "name");
            this.description = clean(description);
            if (priceMinor < 0 || stock < 0) {
                throw new IllegalArgumentException("price and stock must be nonnegative");
            }
            this.priceMinor = priceMinor;
            this.stock = stock;
            this.category = required(category, "category");
            this.brand = clean(brand);
            setImageUrls(imageUrls);
        }
        private Product(Product source) {
            id = source.id;
            name = source.name;
            description = source.description;
            priceMinor = source.priceMinor;
            stock = source.stock;
            category = source.category;
            brand = source.brand;
            imageUrls.addAll(source.imageUrls);
            createdAt = source.createdAt;
            active = source.active;
        }
        public Product snapshot() {
            return new Product(this);
        }
        public void setImageUrls(List<String> urls) {
            Objects.requireNonNull(urls, "image URLs");
            List<String> validated = new ArrayList<>();
            for (String value : urls) {
                String url = required(value, "image URL");
                try {
                    java.net.URI uri = java.net.URI.create(url);
                    String scheme = uri.getScheme();
                    if (!uri.isAbsolute() || uri.getHost() == null || scheme == null
                        || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
                        throw new IllegalArgumentException(
                            "image URL must be an absolute HTTP(S) URL");
                    }
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException("invalid image URL: " + url, e);
                }
                validated.add(url);
            }
            imageUrls.clear();
            imageUrls.addAll(validated);
        }
        public boolean canPurchase(int quantity) {
            return active && quantity > 0 && quantity <= stock;
        }
        public void changeStock(int delta) {
            int updated;
            try {
                updated = Math.addExact(stock, delta);
            } catch (ArithmeticException e) {
                throw new IllegalArgumentException("stock is out of range", e);
            }
            if (updated < 0) {
                throw new IllegalArgumentException("stock cannot be negative");
            }
            stock = updated;
        }
    }

    public static final class Cart {
        public final UUID customerId;
        public final Map<UUID, Integer> quantities = new LinkedHashMap<>();
        public Cart(UUID customerId) {
            this.customerId = Objects.requireNonNull(customerId);
        }
        private Cart(Cart source) {
            customerId = source.customerId;
            quantities.putAll(source.quantities);
        }
        public Cart snapshot() {
            return new Cart(this);
        }
        public void add(Product product, int quantity) {
            if (!product.canPurchase(quantity)) {
                throw new IllegalArgumentException("product unavailable or quantity exceeds stock");
            }
            long total = (long) quantities.getOrDefault(product.id, 0) + quantity;
            if (total > product.stock) {
                throw new IllegalArgumentException("quantity exceeds stock");
            }
            quantities.put(product.id, (int) total);
        }
        public void setQuantity(Product product, int quantity) {
            if (!product.canPurchase(quantity)) {
                throw new IllegalArgumentException("invalid quantity or unavailable product");
            }
            quantities.put(product.id, quantity);
        }
        public long total(Map<UUID, Product> products) {
            long total = 0;
            for (var item : quantities.entrySet()) {
                Product product = products.get(item.getKey());
                if (product == null || !product.active || product.priceMinor < 0
                    || item.getValue() < 1) {
                    throw new IllegalStateException("cart contains an invalid item");
                }
                total =
                    Math.addExact(total, Math.multiplyExact(product.priceMinor, item.getValue()));
            }
            return total;
        }
    }

    public record OrderLine(UUID productId, String productName, int quantity, long unitPriceMinor) {
        public OrderLine {
            Objects.requireNonNull(productId);
            productName = required(productName, "product name");
            if (quantity < 1 || unitPriceMinor < 0) {
                throw new IllegalArgumentException("invalid order line");
            }
        }
        public long totalMinor() {
            return Math.multiplyExact(quantity, unitPriceMinor);
        }
    }

    public static final class Order {
        public final UUID id;
        public final UUID customerId;
        public final List<OrderLine> lines;
        public final Address shippingAddress;
        public final long totalMinor;
        public OrderStatus status = OrderStatus.UNPAID;
        public PaymentStatus paymentStatus;
        public Order(
            UUID customerId, List<OrderLine> lines, Address shippingAddress, long totalMinor) {
            id = UUID.randomUUID();
            this.customerId = Objects.requireNonNull(customerId);
            if (lines.isEmpty() || totalMinor < 0) {
                throw new IllegalArgumentException("order requires items and nonnegative total");
            }
            this.lines = List.copyOf(lines);
            this.shippingAddress = Objects.requireNonNull(shippingAddress);
            this.totalMinor = totalMinor;
        }
        private Order(Order source) {
            id = source.id;
            customerId = source.customerId;
            lines = source.lines;
            shippingAddress = source.shippingAddress;
            totalMinor = source.totalMinor;
            status = source.status;
            paymentStatus = source.paymentStatus;
        }
        public Order snapshot() {
            return new Order(this);
        }
        public void recordPayment(PaymentStatus result, long amountMinor) {
            if (paymentStatus == PaymentStatus.SUCCESS) {
                throw new IllegalStateException("payment already recorded");
            }
            if (amountMinor != totalMinor) {
                throw new IllegalArgumentException("payment amount differs from order total");
            }
            paymentStatus = Objects.requireNonNull(result);
            if (result == PaymentStatus.SUCCESS) {
                status = OrderStatus.PAID;
            }
        }
    }

    public enum SortOption { PRICE_ASC, PRICE_DESC, NEWEST, POPULARITY, RATING }
    public enum ReviewStatus { PENDING, APPROVED }

    public static final class Category {
        public final UUID id;
        public String name;
        public boolean active = true;
        public Category(String name) {
            id = UUID.randomUUID();
            this.name = required(name, "category name");
        }
        private Category(Category source) {
            id = source.id;
            name = source.name;
            active = source.active;
        }
        public Category snapshot() {
            return new Category(this);
        }
    }

    public record Review(
        UUID id, UUID customerId, UUID productId, String text, int rating, ReviewStatus status) {}
    public record ReviewView(UUID productId, String text, int rating) {}
    public record
        StockChange(UUID productId, int delta, UUID managerId, java.time.Instant changedAt) {}

    private static String clean(String value) {
        return value == null ? "" : value.trim();
    }
    private static String required(String value, String field) {
        String result = clean(value);
        if (result.isEmpty()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return result;
    }
}
