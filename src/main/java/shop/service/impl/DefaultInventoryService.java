package shop.service.impl;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import shop.model.Product;
import shop.model.StockChange;
import shop.repository.ProductRepository;
import shop.repository.StockHistoryRepository;
import shop.security.ManagerAuthorizer;
import shop.service.InventoryService;

public final class DefaultInventoryService implements InventoryService {
    private final ProductRepository productRepository;
    private final StockHistoryRepository stockHistoryRepository;
    private final ManagerAuthorizer managerAuthorizer;

    public DefaultInventoryService(
        ProductRepository productRepository,
        StockHistoryRepository stockHistoryRepository,
        ManagerAuthorizer managerAuthorizer
    ) {
        this.productRepository = productRepository;
        this.stockHistoryRepository = stockHistoryRepository;
        this.managerAuthorizer = managerAuthorizer;
    }

    @Override
    public Product changeStock(String managerKey, UUID productId, int delta) {
        UUID managerId = managerAuthorizer.requireManagerId(managerKey);
        if (delta == 0) {
            throw new IllegalArgumentException("stock change must be nonzero");
        }
        Product product = productRepository.findById(productId)
            .filter(Product::isActive)
            .orElseThrow(() -> new IllegalArgumentException("product unavailable"));
        product.changeStock(delta);
        productRepository.save(product);
        stockHistoryRepository.append(
            new StockChange(productId, delta, managerId, Instant.now()));
        return product.snapshot();
    }

    @Override
    public Map<UUID, Integer> stockLevels(String managerKey) {
        managerAuthorizer.requireManagerId(managerKey);
        Map<UUID, Integer> result = new LinkedHashMap<>();
        for (Product product : productRepository.findAll()) {
            result.put(product.getId(), product.getStock());
        }
        return Map.copyOf(result);
    }

    @Override
    public List<StockChange> stockHistory(String managerKey, UUID productId) {
        managerAuthorizer.requireManagerId(managerKey);
        if (!productRepository.existsById(productId)) {
            throw new IllegalArgumentException("product not found");
        }
        return stockHistoryRepository.findByProductId(productId);
    }
}
