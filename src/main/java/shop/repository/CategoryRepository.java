package shop.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import shop.model.Category;

public interface CategoryRepository {
    void save(Category category);
    Optional<Category> findById(UUID id);
    List<Category> findAllActive();
    boolean existsActiveByName(String name);
}
