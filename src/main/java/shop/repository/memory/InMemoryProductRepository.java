package shop.repository.memory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import shop.model.Product;
import shop.repository.ProductRepository;

public final class InMemoryProductRepository implements ProductRepository {
    private final Map<UUID, Product> products = new LinkedHashMap<>();

    @Override
    public void save(Product product) {
        products.put(product.getId(), product);
    }

    @Override
    public Optional<Product> findById(UUID id) {
        return Optional.ofNullable(products.get(id));
    }

    @Override
    public boolean existsById(UUID id) {
        return products.containsKey(id);
    }

    @Override
    public List<Product> findAll() {
        return List.copyOf(products.values());
    }

    @Override
    public List<Product> findAllActive() {
        return products.values()
            .stream()
            .filter(Product::isActive)
            .toList();
    }

    @Override
    public Map<UUID, Product> findAllAsMap() {
        return Map.copyOf(products);
    }
}
