package shop.repository.memory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import shop.model.StockChange;
import shop.repository.StockHistoryRepository;

public final class InMemoryStockHistoryRepository implements StockHistoryRepository {
    private final Map<UUID, List<StockChange>> history = new HashMap<>();

    @Override
    public void append(StockChange change) {
        history.computeIfAbsent(change.productId(), key -> new ArrayList<>()).add(change);
    }

    @Override
    public List<StockChange> findByProductId(UUID productId) {
        return List.copyOf(history.getOrDefault(productId, List.of()));
    }
}
