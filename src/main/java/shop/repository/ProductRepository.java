package shop.repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import shop.model.Product;

public interface ProductRepository {
    void save(Product product);
    Optional<Product> findById(UUID id);
    boolean existsById(UUID id);
    List<Product> findAll();
    List<Product> findAllActive();
    Map<UUID, Product> findAllAsMap();
}
