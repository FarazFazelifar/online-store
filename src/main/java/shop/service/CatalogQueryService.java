package shop.service;

import java.util.List;
import java.util.UUID;
import shop.catalog.ProductSpecification;
import shop.model.Category;
import shop.model.Product;
import shop.model.SortOption;

public interface CatalogQueryService {
    List<Product> products();
    Product productDetails(UUID id);
    List<Product> searchProducts(String term);
    List<Category> categories();
    List<Product> productsInCategory(UUID categoryId);
    List<Product> filterProducts(
        String category, String brand, long minPrice, long maxPrice, int minRating);
    List<Product> filterProducts(
        String category, String brand, long minPrice, long maxPrice, int minRating,
        boolean availableOnly);
    List<Product> filterBySpecification(ProductSpecification specification);
    List<Product> sortProducts(SortOption option);
}
