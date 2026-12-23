package shop.repository.memory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import shop.model.Category;
import shop.repository.CategoryRepository;

public final class InMemoryCategoryRepository implements CategoryRepository {
    private final Map<UUID, Category> categories = new LinkedHashMap<>();

    @Override
    public void save(Category category) {
        categories.put(category.getId(), category);
    }

    @Override
    public Optional<Category> findById(UUID id) {
        return Optional.ofNullable(categories.get(id));
    }

    @Override
    public List<Category> findAllActive() {
        return categories.values()
            .stream()
            .filter(Category::isActive)
            .toList();
    }

    @Override
    public boolean existsActiveByName(String name) {
        if (name == null) {
            return false;
        }
        String trimmed = name.trim();
        return categories.values()
            .stream()
            .anyMatch(c -> c.isActive() && c.getName().equalsIgnoreCase(trimmed));
    }
}
