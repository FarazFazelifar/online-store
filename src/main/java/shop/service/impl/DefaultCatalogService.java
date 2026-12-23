package shop.service.impl;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import shop.catalog.AvailabilitySpecification;
import shop.catalog.BrandSpecification;
import shop.catalog.CategorySpecification;
import shop.catalog.MinRatingSpecification;
import shop.catalog.PriceRangeSpecification;
import shop.catalog.ProductSortStrategy;
import shop.catalog.ProductSpecification;
import shop.catalog.SearchTermSpecification;
import shop.model.Category;
import shop.model.Product;
import shop.model.SortOption;
import shop.model.StockChange;
import shop.repository.CategoryRepository;
import shop.repository.ProductRepository;
import shop.repository.ReviewRepository;
import shop.repository.StockHistoryRepository;
import shop.security.ManagerAuthorizer;
import shop.service.CatalogManagementService;
import shop.service.CatalogQueryService;

public final class DefaultCatalogService
    implements CatalogQueryService, CatalogManagementService {
    private static final int MAX_SEARCH_TERM_LENGTH = 100;

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final StockHistoryRepository stockHistoryRepository;
    private final ReviewRepository reviewRepository;
    private final ManagerAuthorizer managerAuthorizer;
    private final Map<SortOption, ProductSortStrategy> sortStrategies =
        new EnumMap<>(SortOption.class);

    public DefaultCatalogService(
        ProductRepository productRepository,
        CategoryRepository categoryRepository,
        StockHistoryRepository stockHistoryRepository,
        ReviewRepository reviewRepository,
        ManagerAuthorizer managerAuthorizer,
        List<ProductSortStrategy> strategies
    ) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.stockHistoryRepository = stockHistoryRepository;
        this.reviewRepository = reviewRepository;
        this.managerAuthorizer = managerAuthorizer;
        for (ProductSortStrategy strategy : strategies) {
            sortStrategies.put(strategy.option(), strategy);
        }
    }

    @Override
    public List<Product> products() {
        return productRepository.findAllActive().stream().map(Product::snapshot).toList();
    }

    @Override
    public Product productDetails(UUID id) {
        return requireActiveProduct(id).snapshot();
    }

    @Override
    public List<Product> searchProducts(String term) {
        String query = Objects.requireNonNull(term).trim().toLowerCase(Locale.ROOT);
        if (query.length() > MAX_SEARCH_TERM_LENGTH) {
            throw new IllegalArgumentException("search term exceeds 100 characters");
        }
        return filterBySpecification(new SearchTermSpecification(query));
    }

    @Override
    public List<Category> categories() {
        return categoryRepository.findAllActive().stream().map(Category::snapshot).toList();
    }

    @Override
    public List<Product> productsInCategory(UUID categoryId) {
        Category category = categoryRepository.findById(categoryId)
            .filter(Category::isActive)
            .orElseThrow(() -> new IllegalArgumentException("category unavailable"));
        return filterBySpecification(new CategorySpecification(category.getName()));
    }

    @Override
    public List<Product> filterProducts(
        String category, String brand, long minPrice, long maxPrice, int minRating
    ) {
        return filterProducts(category, brand, minPrice, maxPrice, minRating, false);
    }

    @Override
    public List<Product> filterProducts(
        String category, String brand, long minPrice, long maxPrice, int minRating,
        boolean availableOnly
    ) {
        if (minPrice < 0 || maxPrice < minPrice
            || (minRating != -1 && (minRating < 1 || minRating > 5))) {
            throw new IllegalArgumentException("invalid filters");
        }
        if (category != null) {
            requireCategoryName(category);
        }
        ProductSpecification spec = new CategorySpecification(category)
            .and(new BrandSpecification(brand))
            .and(new PriceRangeSpecification(minPrice, maxPrice))
            .and(new AvailabilitySpecification(availableOnly))
            .and(new MinRatingSpecification(minRating, reviewRepository::averageRating));
        return filterBySpecification(spec);
    }

    @Override
    public List<Product> filterBySpecification(ProductSpecification specification) {
        Objects.requireNonNull(specification, "specification is required");
        return productRepository.findAllActive()
            .stream()
            .filter(specification::isSatisfiedBy)
            .map(Product::snapshot)
            .toList();
    }

    @Override
    public List<Product> sortProducts(SortOption option) {
        ProductSortStrategy strategy = sortStrategies.get(Objects.requireNonNull(option));
        if (strategy == null) {
            throw new IllegalArgumentException("unsupported sort option: " + option);
        }
        return productRepository.findAllActive()
            .stream()
            .sorted(strategy.comparator())
            .map(Product::snapshot)
            .toList();
    }

    @Override
    public Category createCategory(String managerKey, String name) {
        managerAuthorizer.requireManagerId(managerKey);
        Category category = new Category(name);
        categoryRepository.save(category);
        return category.snapshot();
    }

    @Override
    public Product createProduct(String managerKey, String name, String description,
        long priceMinor, int stock, String category) {
        managerAuthorizer.requireManagerId(managerKey);
        requireCategoryName(category);
        Product product = new Product(name, description, priceMinor, stock, category);
        productRepository.save(product);
        return product.snapshot();
    }

    @Override
    public Product createProduct(String managerKey, String name, String description,
        long priceMinor, int stock, String category, String brand) {
        managerAuthorizer.requireManagerId(managerKey);
        requireCategoryName(category);
        Product product = new Product(name, description, priceMinor, stock, category, brand);
        productRepository.save(product);
        return product.snapshot();
    }

    @Override
    public Product createProduct(String managerKey, String name, String description,
        long priceMinor, int stock, String category, List<String> imageUrls) {
        managerAuthorizer.requireManagerId(managerKey);
        requireCategoryName(category);
        Product product = new Product(
            name, description, priceMinor, stock, category, "", imageUrls);
        productRepository.save(product);
        return product.snapshot();
    }

    @Override
    public Product editProduct(String managerKey, UUID id, String name, String description,
        long price, int stock, String category) {
        managerAuthorizer.requireManagerId(managerKey);
        return editProduct(
            managerKey, id, name, description, price, stock, category,
            requireActiveProduct(id).getImageUrls());
    }

    @Override
    public Product editProduct(String managerKey, UUID id, String name, String description,
        long price, int stock, String category, List<String> imageUrls) {
        UUID managerId = managerAuthorizer.requireManagerId(managerKey);
        Product product = requireActiveProduct(id);
        requireCategoryName(category);
        int stockDelta = product.updateDetails(
            name, description, price, stock, category, imageUrls);
        if (stockDelta != 0) {
            stockHistoryRepository.append(
                new StockChange(id, stockDelta, managerId, Instant.now()));
        }
        productRepository.save(product);
        return product.snapshot();
    }

    @Override
    public void disableProduct(String managerKey, UUID productId) {
        managerAuthorizer.requireManagerId(managerKey);
        Product product = requireActiveProduct(productId);
        product.disable();
        productRepository.save(product);
    }

    private void requireCategoryName(String name) {
        if (!categoryRepository.existsActiveByName(name)) {
            throw new IllegalArgumentException("category unavailable");
        }
    }

    private Product requireActiveProduct(UUID id) {
        return productRepository.findById(id)
            .filter(Product::isActive)
            .orElseThrow(() -> new IllegalArgumentException("product unavailable"));
    }
}
