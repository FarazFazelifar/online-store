package shop;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;
import java.util.Scanner;
import java.util.Set;
import java.util.UUID;
import shop.catalog.ProductSpecification;
import shop.config.ApplicationContext;
import shop.model.Address;
import shop.model.Cart;
import shop.model.Category;
import shop.model.Customer;
import shop.model.GatewayResult;
import shop.model.Order;
import shop.model.OrderStatus;
import shop.model.PaymentStatus;
import shop.model.Product;
import shop.model.ResetChallenge;
import shop.model.Review;
import shop.model.ReviewView;
import shop.model.SortOption;

public final class Main {
    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("--self-test")) {
            selfTest();
            return;
        }
        ApplicationContext ctx = new ApplicationContext(Set.of("demo-manager"));
        System.out.println("Demo manager key: demo-manager (not real authentication)");
        ctx.catalogManagementService().createCategory("demo-manager", "Stationery");
        ctx.catalogManagementService().createProduct(
            "demo-manager", "Notebook", "Demo catalogue item", 1299, 10, "Stationery");
        ctx.createCli(new Scanner(System.in), System.out).run();
    }

    private static void selfTest() {
        ApplicationContext ctx = new ApplicationContext(Set.of("manager"));
        var auth = ctx.authService();
        var profile = ctx.profileService();
        var catalogQuery = ctx.catalogQueryService();
        var catalogMgmt = ctx.catalogManagementService();
        var inventory = ctx.inventoryService();
        var cartSvc = ctx.cartService();
        var customerOrders = ctx.customerOrderService();
        var managerOrders = ctx.managerOrderService();
        var payment = ctx.paymentService();
        var reviews = ctx.customerReviewService();
        var moderation = ctx.reviewModerationService();

        catalogMgmt.createCategory("manager", "Stationery");
        Customer customer = auth.register(
            "Test Customer", "test@example.com", "5551234", "secret123".toCharArray());
        check(auth.login("test@example.com", "secret123".toCharArray()).getId()
                .equals(customer.getId()),
            "email login succeeds");
        check(auth.login("5551234", "secret123".toCharArray()).getId().equals(customer.getId()),
            "mobile login succeeds");

        // Verify returned snapshots are detached (LSP / Encapsulation)
        customer.addAddress(
            new Address("Injected", "Intruder", "12345678", "Country", "City", "Street", "00000"));
        UUID detachedCheckSession =
            auth.loginSession("test@example.com", "secret123".toCharArray());
        check(profile.viewProfile(detachedCheckSession).getAddresses().isEmpty(),
            "register and login results are detached customer snapshots");
        auth.logout(detachedCheckSession);

        UUID customerSession = auth.loginSession("test@example.com", "secret123".toCharArray());
        expect(IllegalArgumentException.class, () -> cartSvc.cart(customer.getId()));
        check(cartSvc.cart(customerSession).getCustomerId().equals(customer.getId()),
            "cart access requires an authenticated session");
        expect(IllegalArgumentException.class,
            () -> auth.login("test@example.com", "wrongpass".toCharArray()));
        expect(IllegalArgumentException.class,
            () -> auth.register(
                "Duplicate", "other@example.com", "5551234", "secret123".toCharArray()));
        expect(IllegalArgumentException.class,
            () -> auth.register("Bad Email", "invalid-email", "777", "secret123".toCharArray()));
        expect(IllegalArgumentException.class,
            () -> catalogMgmt.createProduct("manager", "Wrong category", "", 1, 1, "Missing"));

        Product product = catalogMgmt.createProduct("manager", "Pen", "Blue ink", 250, 3,
            "Stationery", List.of("https://example.test/pen-front.jpg"));
        check(catalogQuery.productDetails(product.getId()).getImageUrls().equals(
                List.of("https://example.test/pen-front.jpg")),
            "created product image references appear in customer details");
        product.getImageUrls().clear();
        check(catalogQuery.productDetails(product.getId()).getImageUrls().size() == 1,
            "returned product image URL list is detached");

        Product editedProduct = catalogMgmt.editProduct(
            "manager", product.getId(), "Pen", "Blue ink",
            250, 3, "Stationery", List.of("https://example.test/pen-updated.jpg"));
        check(editedProduct.getImageUrls().equals(List.of("https://example.test/pen-updated.jpg"))
                && catalogQuery.productDetails(product.getId()).getImageUrls()
                    .equals(editedProduct.getImageUrls()),
            "manager update persists image URLs into customer detail snapshots");
        expect(IllegalArgumentException.class, () -> catalogMgmt.editProduct(
            "manager", product.getId(), "Pen", "Blue ink", 250, 3, "Stationery",
            List.of("file:///tmp/fake.jpg")));

        product.changeStock(96);
        check(catalogQuery.productDetails(product.getId()).getStock() == 3
                && catalogQuery.productDetails(product.getId()).getPriceMinor() == 250,
            "mutating a returned product snapshot cannot alter stored inventory or price");
        check(catalogQuery.searchProducts("pen").size() == 1,
            "search finds active products by name");
        check(catalogQuery.searchProducts("stationery").size() == 1,
            "search includes category");
        expect(IllegalArgumentException.class,
            () -> catalogQuery.searchProducts("x".repeat(101)));

        // OCP test: custom ProductSpecification without modifying DefaultCatalogService
        ProductSpecification premiumPenSpec =
            p -> p.getPriceMinor() >= 200 && p.getName().startsWith("P");
        check(catalogQuery.filterBySpecification(premiumPenSpec).size() == 1,
            "custom ProductSpecification works via OCP extension");

        expect(SecurityException.class, () -> inventory.changeStock("intruder", product.getId(), 1));
        inventory.changeStock("manager", product.getId(), 2);
        check(catalogQuery.productDetails(product.getId()).getStock() == 5,
            "manager stock adjustment changes inventory");
        check(inventory.stockHistory("manager", product.getId()).size() == 1,
            "stock adjustment is recorded in audit history");
        expect(SecurityException.class, () -> inventory.stockHistory("intruder", product.getId()));
        expect(IllegalArgumentException.class,
            () -> inventory.changeStock("manager", product.getId(), -6));
        expect(IllegalArgumentException.class,
            () -> inventory.changeStock("manager", product.getId(), 0));

        Product limit = catalogMgmt.createProduct(
            "manager", "Limit", "", 1, Integer.MAX_VALUE, "Stationery");
        Cart limitCart = new Cart(customer.getId());
        limitCart.add(limit, Integer.MAX_VALUE);
        expect(IllegalArgumentException.class, () -> limitCart.add(limit, 1));
        check(limitCart.getQuantities().get(limit.getId()) == Integer.MAX_VALUE,
            "cart quantity cannot overflow or mutate on rejection");

        cartSvc.addToCart(customerSession, product.getId(), 2);
        expect(IllegalArgumentException.class,
            () -> cartSvc.addToCart(customerSession, product.getId(), 4));
        Address address =
            new Address("Home", "Test Customer", "12345678", "Country", "City", "Street", "00000");
        profile.addAddress(customerSession, address);
        expect(IllegalArgumentException.class,
            () -> customerOrders.checkout(customerSession,
                new Address("Other", "Other", "12345678", "Country", "City", "Street", "00000")));
        Order order = customerOrders.checkout(customerSession, address);
        check(order.getTotalMinor() == 500, "order total uses unit price times quantity");
        order.recordPayment(PaymentStatus.SUCCESS, 500);
        check(customerOrders.orderDetails(customerSession, order.getId()).getStatus()
                == OrderStatus.UNPAID,
            "mutating a returned order snapshot cannot change stored payment state");
        check(catalogQuery.productDetails(product.getId()).getStock() == 3
                && cartSvc.cart(customerSession).isEmpty(),
            "checkout decrements stock and clears cart");

        GatewayResult gatewayResult =
            payment.simulateGatewayResult(customerSession, order.getId(), PaymentStatus.FAILED);
        GatewayResult forgedResult = new GatewayResult(
            gatewayResult.orderId(), gatewayResult.amountMinor() + 1,
            gatewayResult.status(), gatewayResult.reference(), gatewayResult.signature());
        expect(SecurityException.class,
            () -> payment.recordVerifiedPayment(customerSession, forgedResult));
        payment.recordVerifiedPayment(customerSession, gatewayResult);
        expect(IllegalStateException.class,
            () -> payment.recordVerifiedPayment(customerSession, gatewayResult));
        check(customerOrders.orderDetails(customerSession, order.getId()).getStatus()
                == OrderStatus.UNPAID,
            "failed payment leaves order unpaid and receipt replay is rejected");
        payment.payDemo(customerSession, order.getId(), PaymentStatus.SUCCESS);
        check(customerOrders.orderDetails(customerSession, order.getId()).getStatus()
                == OrderStatus.PAID,
            "successful retry after failed payment marks order paid");
        expect(IllegalStateException.class,
            () -> payment.payDemo(customerSession, order.getId(), PaymentStatus.SUCCESS));
        check(customerOrders.orderDetails(customerSession, order.getId()).getId()
                .equals(order.getId()),
            "customer can view own order details");
        expect(IllegalArgumentException.class,
            () -> customerOrders.orderDetails(UUID.randomUUID(), order.getId()));

        UUID tempSession = auth.loginSession("test@example.com", "secret123".toCharArray());
        auth.logout(tempSession);
        expect(IllegalArgumentException.class, () -> cartSvc.cart(tempSession));
        expect(IllegalArgumentException.class, () -> auth.logout(tempSession));

        ResetChallenge challenge = auth.requestPasswordReset("test@example.com");
        expect(IllegalArgumentException.class,
            () -> auth.verifyPasswordResetContact(challenge.id(), "wrong"));
        UUID reset = auth.verifyPasswordResetContact(challenge.id(), challenge.demoCode());
        auth.resetPassword(reset, "newsecret1".toCharArray());
        check(auth.login("test@example.com", "newsecret1".toCharArray()).getId()
                .equals(customer.getId()),
            "one-time password reset updates password");
        expect(IllegalArgumentException.class,
            () -> auth.resetPassword(reset, "another123".toCharArray()));

        testAddressState(ctx, customerSession);

        Cart exposedCart = cartSvc.cart(customerSession);
        exposedCart.getQuantities().put(product.getId(), 99);
        check(cartSvc.cart(customerSession).isEmpty(),
            "mutating returned cart cannot alter stored quantities");

        Category category = catalogMgmt.createCategory("manager", "Stationery");
        category.deactivate();
        check(catalogQuery.categories().stream().anyMatch(
                c -> c.getId().equals(category.getId()) && c.isActive()
                    && c.getName().equals("Stationery"))
                && catalogQuery.productsInCategory(category.getId()).stream()
                    .anyMatch(p -> p.getId().equals(product.getId())),
            "mutating created category snapshot cannot alter stored catalog state");

        Product second = testCatalogCartAndManagerInventory(ctx, customer, customerSession, product);
        testRatingsAndReviews(ctx, customerSession, product, second);
        catalogMgmt.disableProduct("manager", second.getId());
        check(catalogQuery.products().stream()
                .noneMatch(p -> p.getId().equals(second.getId())),
            "disabled product is hidden from catalogue");
        cliFlowTest();
        System.out.println("PASS: account, address, catalogue, cart, checkout/payment, orders, "
            + "ratings/reviews, manager flows, and SOLID architecture checks");
    }

    private static Product testCatalogCartAndManagerInventory(
        ApplicationContext ctx, Customer customer, UUID customerSession, Product product
    ) {
        var auth = ctx.authService();
        var profile = ctx.profileService();
        var catalogQuery = ctx.catalogQueryService();
        var catalogMgmt = ctx.catalogManagementService();
        var inventory = ctx.inventoryService();
        var cartSvc = ctx.cartService();
        var managerOrders = ctx.managerOrderService();

        check(catalogQuery.filterProducts("Stationery", null, 0, 1000, -1).stream()
                .anyMatch(p -> p.getId().equals(product.getId())),
            "category and price filters match");
        expect(IllegalArgumentException.class,
            () -> catalogQuery.filterProducts("Missing", null, 0, 1000, -1));
        expect(IllegalArgumentException.class,
            () -> catalogQuery.filterProducts(null, null, 0, 1000, 6));
        check(catalogQuery.sortProducts(SortOption.PRICE_ASC).getFirst().getPriceMinor()
                <= catalogQuery.sortProducts(SortOption.PRICE_ASC).getLast().getPriceMinor(),
            "price sort is ordered");

        cartSvc.setCartQuantity(customerSession, product.getId(), 1);
        cartSvc.removeFromCart(customerSession, product.getId());
        cartSvc.addToCart(customerSession, product.getId(), 1);
        cartSvc.emptyCart(customerSession);
        expect(IllegalArgumentException.class,
            () -> cartSvc.removeFromCart(customerSession, product.getId()));

        Customer updatedCustomer = profile.updateProfile(
            customerSession, "Updated Customer", "new@example.com", "5551234");
        check(updatedCustomer.getName().equals("Updated Customer")
                && auth.login("new@example.com", "newsecret1".toCharArray()).getId()
                    .equals(customer.getId()),
            "profile contact changes update the login index");
        expect(IllegalArgumentException.class,
            () -> profile.updateProfile(customerSession, "", "lost@example.com", "5551234"));

        Product secondProduct = catalogMgmt.createProduct(
            "manager", "Pencil", "HB", 100, 4, "Stationery", "Acme");
        Product soldOutProduct = catalogMgmt.createProduct(
            "manager", "Sold out", "No stock", 25, 0, "Stationery");
        check(catalogQuery.filterProducts(null, null, 0, 1000, -1, true).stream()
                .noneMatch(p -> p.getId().equals(soldOutProduct.getId())),
            "availability filter excludes out-of-stock products");
        expect(IllegalArgumentException.class,
            () -> catalogQuery.filterProducts(null, null, 0, 1000, 0));
        check(catalogQuery.filterProducts(null, "acme", 0, 1000, -1).stream()
                    .anyMatch(p -> p.getId().equals(secondProduct.getId()))
                && catalogQuery.filterProducts(null, "other", 0, 1000, -1).stream()
                    .noneMatch(p -> p.getId().equals(secondProduct.getId())),
            "brand filter applies");

        catalogMgmt.createCategory("manager", "Writing");
        catalogMgmt.editProduct(
            "manager", secondProduct.getId(), "Pencil", "HB2", 150, 6, "Writing");
        check(catalogQuery.productDetails(secondProduct.getId()).getPriceMinor() == 150
                && catalogQuery.productDetails(secondProduct.getId()).getCategory()
                    .equals("Writing"),
            "manager edits product details and category");
        check(inventory.stockLevels("manager").get(secondProduct.getId()) == 6
                && inventory.stockHistory("manager", secondProduct.getId()).size() == 1
                && inventory.stockHistory("manager", secondProduct.getId()).getFirst().delta() == 2,
            "manager product edit audits its stock increase");
        catalogMgmt.editProduct(
            "manager", secondProduct.getId(), "Pencil", "HB2", 150, 6, "Writing");
        check(inventory.stockHistory("manager", secondProduct.getId()).size() == 1,
            "unchanged stock does not create an audit entry");
        expect(SecurityException.class, () -> managerOrders.managerOrders("intruder", null));
        return secondProduct;
    }

    private static void testRatingsAndReviews(
        ApplicationContext ctx, UUID customerSession, Product product, Product secondProduct
    ) {
        var catalogQuery = ctx.catalogQueryService();
        var reviews = ctx.customerReviewService();
        var moderation = ctx.reviewModerationService();
        var managerOrders = ctx.managerOrderService();

        Order paidOrder = makePaidOrder(ctx, customerSession, product);
        reviews.rateProduct(customerSession, product.getId(), 4);
        check(reviews.averageRating(product.getId()) == 4.0
                && catalogQuery.filterProducts(null, null, 0, 1000, 4).stream()
                    .anyMatch(p -> p.getId().equals(product.getId()))
                && catalogQuery.sortProducts(SortOption.RATING).getFirst().getId()
                    .equals(product.getId()),
            "a paid buyer can rate a product without writing a review");
        expect(IllegalStateException.class,
            () -> reviews.rateProduct(customerSession, secondProduct.getId(), 4));
        expect(IllegalArgumentException.class,
            () -> reviews.rateProduct(customerSession, product.getId(), 0));

        Review review = reviews.submitReview(customerSession, product.getId(), "Useful item", 5);
        expect(IllegalStateException.class,
            () -> reviews.submitReview(customerSession, product.getId(), "Duplicate", 4));
        check(reviews.approvedReviews(product.getId()).isEmpty(), "pending review is hidden");
        moderation.approveReview("manager", review.id());
        ReviewView publishedReview = reviews.approvedReviews(product.getId()).getFirst();
        check(publishedReview.productId().equals(product.getId())
                && publishedReview.text().equals("Useful item")
                && publishedReview.rating() == 5
                && reviews.averageRating(product.getId()) == 5.0
                && catalogQuery.filterProducts(null, null, 0, 1000, 5).stream()
                    .anyMatch(p -> p.getId().equals(product.getId())),
            "approved review is public and upserts its rating without duplicate averaging");
        expect(IllegalArgumentException.class,
            () -> reviews.submitReview(UUID.randomUUID(), product.getId(), "No", 5));
        check(managerOrders.managerOrders("manager", OrderStatus.PAID).stream()
                .anyMatch(order -> order.getId().equals(paidOrder.getId())),
            "manager filters orders by status");
    }

    private static void cliFlowTest() {
        ApplicationContext ctx = new ApplicationContext(Set.of("test-manager"));
        ctx.catalogManagementService().createCategory("test-manager", "CategoryOnly");
        Product product = ctx.catalogManagementService().createProduct(
            "test-manager", "Demo item", "CLI test", 100, 4, "CategoryOnly");
        String input = String.join("\n", "6", "CategoryOnly", "CategoryOnly", "", "0",
            "999999999", "", "n", "PRICE_ASC", "1", "CLI Customer", "cli@example.com", "5559999",
            "password123", "3", "2", "cli@example.com", "password123", "5", "", "", "", "8",
            product.getId().toString(), "2", "10", "Home", "CLI Customer", "12345678", "Country",
            "City", "Street", "00000", "11", "FAILED", "11", "SUCCESS", "17",
            product.getId().toString(), "5", "12", "", "0", "");
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ctx.createCli(new Scanner(input), new PrintStream(output)).run();
        String transcript = output.toString();
        check(transcript.contains("Registered and signed in")
                && transcript.contains("Demo item") && transcript.contains("Created unpaid order")
                && transcript.contains("Demo payment failed; order remains unpaid")
                && transcript.contains("Demo payment recorded") && transcript.contains("PAID")
                && transcript.contains("Rating saved"),
            "CLI registration, checkout, payment, and order history run end to end");
        check(ctx.catalogQueryService().productDetails(product.getId()).getStock() == 2,
            "CLI checkout updates inventory");

        String managerInput = String.join("\n", "15", "test-manager", "2",
            product.getId().toString(), "1", "15", "test-manager", "8",
            product.getId().toString(), "0", "");
        output.reset();
        ctx.createCli(new Scanner(managerInput), new PrintStream(output)).run();
        check(output.toString().contains("StockChange"),
            "CLI manager stock adjustment and audit-history lookup work end to end");
        check(ctx.catalogQueryService().productDetails(product.getId()).getStock() == 3
                && ctx.inventoryService().stockHistory("test-manager", product.getId()).size() == 1,
            "CLI manager adjustment is audited exactly once");
    }

    private static void testAddressState(ApplicationContext ctx, UUID customerSession) {
        var profile = ctx.profileService();
        Address home = profile.addAddress(customerSession,
            new Address("Home", "Test Customer", "12345678", "Country", "City", "Street", "00000"));
        profile.selectDefaultAddress(customerSession, home);
        Address work = profile.updateAddress(customerSession,
            new Address("Home", "Test Customer", "12345678", "Country", "City", "Street", "00000"),
            new Address("Work", "Test Customer", "12345678", "Country", "City", "Office", "00001"));
        check(profile.viewProfile(customerSession).getDefaultAddress().equals(work),
            "editing default address preserves selection");
        profile.deleteAddress(customerSession, new Address("Work", "Test Customer", "12345678",
            "Country", "City", "Office", "00001"));
        check(profile.viewProfile(customerSession).getDefaultAddress() == null,
            "deleting default address clears it");
        Address savedAddress = profile.addAddress(customerSession,
            new Address(
                "Saved", "Test Customer", "12345678", "Country", "City", "Street", "00000"));
        expect(IllegalArgumentException.class,
            () -> profile.updateAddress(customerSession, savedAddress, null));
        check(profile.viewProfile(customerSession).getAddresses().contains(savedAddress),
            "a rejected null address update preserves the saved address");
    }

    private static Order makePaidOrder(ApplicationContext ctx, UUID session, Product product) {
        ctx.cartService().addToCart(session, product.getId(), 1);
        Address address = new Address(
            "Review order", "Test Customer", "12345678", "Country", "City", "Street", "00000");
        ctx.profileService().addAddress(session, address);
        Order order = ctx.customerOrderService().checkout(session, address);
        ctx.paymentService().payDemo(session, order.getId(), PaymentStatus.SUCCESS);
        return order;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void expect(Class<? extends RuntimeException> type, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            if (type.isInstance(e)) {
                return;
            }
            throw e;
        }
        throw new AssertionError("expected " + type.getSimpleName());
    }
}
