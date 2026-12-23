package shop.config;

import java.io.PrintStream;
import java.security.SecureRandom;
import java.util.List;
import java.util.Scanner;
import java.util.Set;
import shop.catalog.NewestSortStrategy;
import shop.catalog.PopularitySortStrategy;
import shop.catalog.PriceAscSortStrategy;
import shop.catalog.PriceDescSortStrategy;
import shop.catalog.ProductSortStrategy;
import shop.catalog.RatingSortStrategy;
import shop.cli.ConsoleIO;
import shop.cli.CustomerCliHandler;
import shop.cli.ManagerCliHandler;
import shop.cli.StoreCli;
import shop.repository.CartRepository;
import shop.repository.CategoryRepository;
import shop.repository.CustomerRepository;
import shop.repository.OrderRepository;
import shop.repository.PaymentReceiptRepository;
import shop.repository.ProductRepository;
import shop.repository.ReviewRepository;
import shop.repository.SessionRepository;
import shop.repository.StockHistoryRepository;
import shop.repository.memory.InMemoryCartRepository;
import shop.repository.memory.InMemoryCategoryRepository;
import shop.repository.memory.InMemoryCustomerRepository;
import shop.repository.memory.InMemoryOrderRepository;
import shop.repository.memory.InMemoryPaymentReceiptRepository;
import shop.repository.memory.InMemoryProductRepository;
import shop.repository.memory.InMemoryReviewRepository;
import shop.repository.memory.InMemorySessionRepository;
import shop.repository.memory.InMemoryStockHistoryRepository;
import shop.security.HmacDemoPaymentGateway;
import shop.security.KeySetManagerAuthorizer;
import shop.security.ManagerAuthorizer;
import shop.security.PasswordHasher;
import shop.security.PaymentGateway;
import shop.security.Pbkdf2PasswordHasher;
import shop.service.AuthService;
import shop.service.CartService;
import shop.service.CatalogManagementService;
import shop.service.CatalogQueryService;
import shop.service.CustomerOrderService;
import shop.service.CustomerProfileService;
import shop.service.CustomerReviewService;
import shop.service.InventoryService;
import shop.service.ManagerOrderService;
import shop.service.PaymentService;
import shop.service.ReviewModerationService;
import shop.service.impl.DefaultAuthService;
import shop.service.impl.DefaultCartService;
import shop.service.impl.DefaultCatalogService;
import shop.service.impl.DefaultCustomerProfileService;
import shop.service.impl.DefaultInventoryService;
import shop.service.impl.DefaultOrderService;
import shop.service.impl.DefaultPaymentService;
import shop.service.impl.DefaultReviewService;

/**
 * Composition root wiring repositories, security providers, sort strategies,
 * focused services, and CLI handlers via constructor Dependency Injection (DIP).
 */
public final class ApplicationContext {
    private final AuthService authService;
    private final CustomerProfileService profileService;
    private final CatalogQueryService catalogQueryService;
    private final CatalogManagementService catalogManagementService;
    private final InventoryService inventoryService;
    private final CartService cartService;
    private final CustomerOrderService customerOrderService;
    private final ManagerOrderService managerOrderService;
    private final PaymentService paymentService;
    private final CustomerReviewService customerReviewService;
    private final ReviewModerationService reviewModerationService;

    public ApplicationContext(Set<String> managerKeys) {
        SecureRandom random = new SecureRandom();

        // Low-level persistence modules
        CustomerRepository customerRepo = new InMemoryCustomerRepository();
        SessionRepository sessionRepo = new InMemorySessionRepository();
        CategoryRepository categoryRepo = new InMemoryCategoryRepository();
        ProductRepository productRepo = new InMemoryProductRepository();
        CartRepository cartRepo = new InMemoryCartRepository();
        OrderRepository orderRepo = new InMemoryOrderRepository();
        StockHistoryRepository stockHistoryRepo = new InMemoryStockHistoryRepository();
        ReviewRepository reviewRepo = new InMemoryReviewRepository();
        PaymentReceiptRepository receiptRepo = new InMemoryPaymentReceiptRepository();

        // Security & gateway modules
        PasswordHasher passwordHasher = new Pbkdf2PasswordHasher(random);
        ManagerAuthorizer managerAuthorizer = new KeySetManagerAuthorizer(managerKeys);
        PaymentGateway paymentGateway = new HmacDemoPaymentGateway(random);

        // Extensible sort strategies (OCP)
        List<ProductSortStrategy> sortStrategies = List.of(
            new PriceAscSortStrategy(),
            new PriceDescSortStrategy(),
            new NewestSortStrategy(),
            new PopularitySortStrategy(orderRepo),
            new RatingSortStrategy(reviewRepo)
        );

        // Cohesive domain services (SRP, ISP, DIP)
        this.authService = new DefaultAuthService(
            customerRepo, sessionRepo, cartRepo, passwordHasher, random);
        this.profileService = new DefaultCustomerProfileService(authService, customerRepo);
        DefaultCatalogService catalogService = new DefaultCatalogService(
            productRepo, categoryRepo, stockHistoryRepo, reviewRepo,
            managerAuthorizer, sortStrategies);
        this.catalogQueryService = catalogService;
        this.catalogManagementService = catalogService;
        this.inventoryService = new DefaultInventoryService(
            productRepo, stockHistoryRepo, managerAuthorizer);
        this.cartService = new DefaultCartService(authService, cartRepo, productRepo);
        DefaultOrderService orderService = new DefaultOrderService(
            authService, cartRepo, productRepo, orderRepo, managerAuthorizer);
        this.customerOrderService = orderService;
        this.managerOrderService = orderService;
        this.paymentService = new DefaultPaymentService(
            authService, orderRepo, paymentGateway, receiptRepo);
        DefaultReviewService reviewService = new DefaultReviewService(
            authService, productRepo, orderRepo, reviewRepo, managerAuthorizer);
        this.customerReviewService = reviewService;
        this.reviewModerationService = reviewService;
    }

    public AuthService authService() { return authService; }
    public CustomerProfileService profileService() { return profileService; }
    public CatalogQueryService catalogQueryService() { return catalogQueryService; }
    public CatalogManagementService catalogManagementService() { return catalogManagementService; }
    public InventoryService inventoryService() { return inventoryService; }
    public CartService cartService() { return cartService; }
    public CustomerOrderService customerOrderService() { return customerOrderService; }
    public ManagerOrderService managerOrderService() { return managerOrderService; }
    public PaymentService paymentService() { return paymentService; }
    public CustomerReviewService customerReviewService() { return customerReviewService; }
    public ReviewModerationService reviewModerationService() { return reviewModerationService; }

    public StoreCli createCli(Scanner in, PrintStream out) {
        ConsoleIO io = new ConsoleIO(in, out);
        CustomerCliHandler customerHandler = new CustomerCliHandler(
            io, authService, profileService, catalogQueryService,
            cartService, customerOrderService, paymentService, customerReviewService);
        ManagerCliHandler managerHandler = new ManagerCliHandler(
            io, catalogManagementService, inventoryService,
            managerOrderService, reviewModerationService);
        return new StoreCli(io, customerHandler, managerHandler);
    }
}
