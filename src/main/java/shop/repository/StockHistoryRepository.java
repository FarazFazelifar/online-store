package shop.repository;

import java.util.List;
import java.util.UUID;
import shop.model.StockChange;

public interface StockHistoryRepository {
    void append(StockChange change);
    List<StockChange> findByProductId(UUID productId);
}
