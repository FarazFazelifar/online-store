package shop.model;

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class Product implements Snapshotable<Product> {
    private final UUID id;
    private String name;
    private String description;
    private long priceMinor;
    private int stock;
    private String category;
    private String brand;
    private final List<String> imageUrls = new ArrayList<>();
    private final Instant createdAt;
    private boolean active = true;

    public Product(String name, String description, long priceMinor, int stock, String category) {
        this(name, description, priceMinor, stock, category, "", List.of());
    }

    public Product(
        String name, String description, long priceMinor, int stock, String category, String brand
    ) {
        this(name, description, priceMinor, stock, category, brand, List.of());
    }

    public Product(
        String name,
        String description,
        long priceMinor,
        int stock,
        String category,
        String brand,
        List<String> imageUrls
    ) {
        this.id = UUID.randomUUID();
        this.createdAt = Instant.now();
        this.name = ValidationUtils.required(name, "name");
        this.description = ValidationUtils.clean(description);
        if (priceMinor < 0 || stock < 0) {
            throw new IllegalArgumentException("price and stock must be nonnegative");
        }
        this.priceMinor = priceMinor;
        this.stock = stock;
        this.category = ValidationUtils.required(category, "category");
        this.brand = ValidationUtils.clean(brand);
        setImageUrls(imageUrls);
    }

    private Product(Product source) {
        this.id = source.id;
        this.name = source.name;
        this.description = source.description;
        this.priceMinor = source.priceMinor;
        this.stock = source.stock;
        this.category = source.category;
        this.brand = source.brand;
        this.imageUrls.addAll(source.imageUrls);
        this.createdAt = source.createdAt;
        this.active = source.active;
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public long getPriceMinor() { return priceMinor; }
    public int getStock() { return stock; }
    public String getCategory() { return category; }
    public String getBrand() { return brand; }
    public List<String> getImageUrls() { return new ArrayList<>(imageUrls); }
    public Instant getCreatedAt() { return createdAt; }
    public boolean isActive() { return active; }

    public void disable() {
        this.active = false;
    }

    public int updateDetails(
        String name,
        String description,
        long priceMinor,
        int stock,
        String category,
        List<String> imageUrls
    ) {
        Product validated = new Product(
            name, description, priceMinor, stock, category, this.brand, imageUrls);
        int stockDelta = validated.stock - this.stock;
        this.name = validated.name;
        this.description = validated.description;
        this.priceMinor = validated.priceMinor;
        this.stock = validated.stock;
        this.category = validated.category;
        this.imageUrls.clear();
        this.imageUrls.addAll(validated.imageUrls);
        return stockDelta;
    }

    public void setImageUrls(List<String> urls) {
        Objects.requireNonNull(urls, "image URLs");
        List<String> validated = new ArrayList<>();
        for (String value : urls) {
            String url = ValidationUtils.required(value, "image URL");
            try {
                URI uri = URI.create(url);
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

    @Override
    public Product snapshot() {
        return new Product(this);
    }
}
