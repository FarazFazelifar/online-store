package shop.service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import shop.model.Product;
import shop.model.StockChange;

public interface InventoryService {
    Product changeStock(String managerKey, UUID productId, int delta);
    Map<UUID, Integer> stockLevels(String managerKey);
    List<StockChange> stockHistory(String managerKey, UUID productId);
}
