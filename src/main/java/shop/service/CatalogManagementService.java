package shop.service;

import java.util.List;
import java.util.UUID;
import shop.model.Category;
import shop.model.Product;

public interface CatalogManagementService {
    Category createCategory(String managerKey, String name);
    Product createProduct(String managerKey, String name, String description,
        long priceMinor, int stock, String category);
    Product createProduct(String managerKey, String name, String description,
        long priceMinor, int stock, String category, String brand);
    Product createProduct(String managerKey, String name, String description,
        long priceMinor, int stock, String category, List<String> imageUrls);
    Product editProduct(String managerKey, UUID id, String name, String description,
        long price, int stock, String category);
    Product editProduct(String managerKey, UUID id, String name, String description,
        long price, int stock, String category, List<String> imageUrls);
    void disableProduct(String managerKey, UUID productId);
}
