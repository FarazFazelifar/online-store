package shop;

import shop.cli.StoreCli;
import shop.model.Model.*;
import shop.service.StoreService;
import java.io.*;
import java.util.*;

public final class Main {
    public static void main(String[] args) {
        if (args.length > 0 && args[0].equals("--self-test")) {
            selfTest();
            return;
        }
        StoreService service = new StoreService(Set.of("demo-manager"));
        System.out.println("Demo manager key: demo-manager (not real authentication)");
        service.createCategory("demo-manager", "Stationery");
        service.createProduct(
            "demo-manager", "Notebook", "Demo catalogue item", 1299, 10, "Stationery");
        new StoreCli(service, new Scanner(System.in)).run();
    }

    private static void selfTest() {
        StoreService service = new StoreService(Set.of("manager"));
        service.createCategory("manager", "Stationery");
        Customer customer = service.register(
            "Test Customer", "test@example.com", "5551234", "secret123".toCharArray());
        check(service.login("test@example.com", "secret123".toCharArray()).id.equals(customer.id),
            "email login succeeds");
        check(service.login("5551234", "secret123".toCharArray()).id.equals(customer.id),
            "mobile login succeeds");
        customer.name = "Changed registration result";
        customer.contact = new Contact("wrong@example.com", "0000000");
        customer.addresses.add(
            new Address("Injected", "Intruder", "12345678", "Country", "City", "Street", "00000"));
        Customer loginResult = service.login("test@example.com", "secret123".toCharArray());
        loginResult.name = "Changed login result";
        loginResult.addresses.clear();
        UUID detachedCheckSession =
            service.loginSession("test@example.com", "secret123".toCharArray());
        check(service.viewProfile(detachedCheckSession).name.equals("Test Customer"),
            "register and login results are detached customer snapshots");
        service.logout(detachedCheckSession);
        UUID customerSession = service.loginSession("test@example.com", "secret123".toCharArray());
        expect(IllegalArgumentException.class, () -> service.cart(customer.id));
        check(service.cart(customerSession).customerId.equals(customer.id),
            "cart access requires an authenticated session");
        expect(IllegalArgumentException.class,
            () -> service.login("test@example.com", "wrongpass".toCharArray()));
        expect(IllegalArgumentException.class,
            ()
                -> service.register(
                    "Duplicate", "other@example.com", "5551234", "secret123".toCharArray()));
        expect(IllegalArgumentException.class,
            () -> service.register("Bad Email", "invalid-email", "777", "secret123".toCharArray()));
        expect(IllegalArgumentException.class,
            () -> service.createProduct("manager", "Wrong category", "", 1, 1, "Missing"));
        Product product = service.createProduct("manager", "Pen", "Blue ink", 250, 3,
            "Stationery", List.of("https://example.test/pen-front.jpg"));
        check(service.productDetails(product.id).imageUrls.equals(
                List.of("https://example.test/pen-front.jpg")),
            "created product image references appear in customer details");
        product.imageUrls.clear();
        check(service.productDetails(product.id).imageUrls.size() == 1,
            "returned product image URL list is detached");
        Product editedProduct = service.editProduct("manager", product.id, "Pen", "Blue ink",
            250, 3, "Stationery", List.of("https://example.test/pen-updated.jpg"));
        check(editedProduct.imageUrls.equals(List.of("https://example.test/pen-updated.jpg"))
                && service.productDetails(product.id).imageUrls.equals(editedProduct.imageUrls),
            "manager update persists image URLs into customer detail snapshots");
        expect(IllegalArgumentException.class, () -> service.editProduct("manager", product.id,
            "Pen", "Blue ink", 250, 3, "Stationery", List.of("file:///tmp/fake.jpg")));
        product.stock = 99;
        product.priceMinor = 0;
        product.active = false;
        check(service.productDetails(product.id).stock == 3
                && service.productDetails(product.id).priceMinor == 250,
            "mutating a returned product snapshot cannot alter stored inventory or price");
        check(service.searchProducts("pen").size() == 1, "search finds active products by name");
        check(service.searchProducts("stationery").size() == 1, "search includes category");
        expect(IllegalArgumentException.class, () -> service.searchProducts("x".repeat(101)));
        expect(SecurityException.class, () -> service.changeStock("intruder", product.id, 1));
        service.changeStock("manager", product.id, 2);
        check(service.productDetails(product.id).stock == 5,
            "manager stock adjustment changes inventory");
        check(service.stockHistory("manager", product.id).size() == 1,
            "stock adjustment is recorded in audit history");
        expect(SecurityException.class, () -> service.stockHistory("intruder", product.id));
        expect(
            IllegalArgumentException.class, () -> service.changeStock("manager", product.id, -6));
        expect(IllegalArgumentException.class, () -> service.changeStock("manager", product.id, 0));
        Product limit = service.createProduct("manager", "Limit", "", 1, Integer.MAX_VALUE,
            "Stationery");
        Cart limitCart = new Cart(customer.id);
        limitCart.add(limit, Integer.MAX_VALUE);
        expect(IllegalArgumentException.class, () -> limitCart.add(limit, 1));
        check(limitCart.quantities.get(limit.id) == Integer.MAX_VALUE,
            "cart quantity cannot overflow or mutate on rejection");
        service.addToCart(customerSession, product.id, 2);
        expect(IllegalArgumentException.class,
            () -> service.addToCart(customerSession, product.id, 4));
        Address address =
            new Address("Home", "Test Customer", "12345678", "Country", "City", "Street", "00000");
        service.addAddress(customerSession, address);
        expect(IllegalArgumentException.class,
            ()
                -> service.checkout(customerSession,
                    new Address(
                        "Other", "Other", "12345678", "Country", "City", "Street", "00000")));
        Order order = service.checkout(customerSession, address);
        check(order.totalMinor == 500, "order total uses unit price times quantity");
        order.status = OrderStatus.PAID;
        order.paymentStatus = PaymentStatus.SUCCESS;
        check(service.orderDetails(customerSession, order.id).status == OrderStatus.UNPAID,
            "mutating a returned order snapshot cannot change stored payment state");
        check(service.productDetails(product.id).stock == 3
                && service.cart(customerSession).quantities.isEmpty(),
            "checkout decrements stock and clears cart");
        GatewayResult gatewayResult =
            service.simulateGatewayResult(customerSession, order.id, PaymentStatus.FAILED);
        GatewayResult forgedResult =
            new GatewayResult(gatewayResult.orderId(), gatewayResult.amountMinor() + 1,
                gatewayResult.status(), gatewayResult.reference(), gatewayResult.signature());
        expect(SecurityException.class,
            () -> service.recordVerifiedPayment(customerSession, forgedResult));
        service.recordVerifiedPayment(customerSession, gatewayResult);
        expect(IllegalStateException.class,
            () -> service.recordVerifiedPayment(customerSession, gatewayResult));
        check(service.orderDetails(customerSession, order.id).status == OrderStatus.UNPAID,
            "failed payment leaves order unpaid and receipt replay is rejected");
        service.payDemo(customerSession, order.id, PaymentStatus.SUCCESS);
        check(service.orderDetails(customerSession, order.id).status == OrderStatus.PAID,
            "successful retry after failed payment marks order paid");
        expect(IllegalStateException.class,
            () -> service.payDemo(customerSession, order.id, PaymentStatus.SUCCESS));
        check(service.orderDetails(customerSession, order.id).id.equals(order.id),
            "customer can view own order details");
        expect(IllegalArgumentException.class,
            () -> service.orderDetails(UUID.randomUUID(), order.id));
        UUID session = service.loginSession("test@example.com", "secret123".toCharArray());
        service.logout(session);
        expect(IllegalArgumentException.class, () -> service.cart(session));
        expect(IllegalArgumentException.class, () -> service.logout(session));
        ResetChallenge challenge = service.requestPasswordReset("test@example.com");
        expect(IllegalArgumentException.class,
            () -> service.verifyPasswordResetContact(challenge.id(), "wrong"));
        UUID reset = service.verifyPasswordResetContact(challenge.id(), challenge.demoCode());
        service.resetPassword(reset, "newsecret1".toCharArray());
        check(service.login("test@example.com", "newsecret1".toCharArray()).id.equals(customer.id),
            "one-time password reset updates password");
        expect(IllegalArgumentException.class,
            () -> service.resetPassword(reset, "another123".toCharArray()));
        testAddressState(service, customerSession);
        Cart exposedCart = service.cart(customerSession);
        exposedCart.quantities.put(product.id, 99);
        check(service.cart(customerSession).quantities.isEmpty(),
            "mutating returned cart cannot alter stored quantities");
        Category category = service.createCategory("manager", "Stationery");
        category.name = "Caller mutation";
        category.active = false;
        check(service.categories().stream().anyMatch(
                categoryEntry -> categoryEntry.id.equals(category.id)
                    && categoryEntry.active && categoryEntry.name.equals("Stationery"))
                && service.productsInCategory(category.id)
                    .stream()
                    .anyMatch(matchedProduct -> matchedProduct.id.equals(product.id)),
            "mutating created category cannot alter stored catalog state");
        Category listedCategory = service.categories()
                                      .stream()
                                      .filter(categoryEntry ->
                                          categoryEntry.id.equals(category.id))
                                      .findFirst()
                                      .orElseThrow();
        listedCategory.name = "Listed mutation";
        listedCategory.active = false;
        check(service.categories().stream().anyMatch(
                categoryEntry -> categoryEntry.id.equals(category.id)
                    && categoryEntry.active && categoryEntry.name.equals("Stationery"))
                && service.productsInCategory(category.id)
                    .stream()
                    .anyMatch(matchedProduct -> matchedProduct.id.equals(product.id)),
            "mutating a returned category cannot alter catalog classification or availability");
        Product second = testCatalogCartAndManagerInventory(
            service, customer, customerSession, product);
        testRatingsAndReviews(service, customerSession, product, second);
        service.disableProduct("manager", second.id);
        check(service.products().stream()
                .noneMatch(matchedProduct -> matchedProduct.id.equals(second.id)),
            "disabled product is hidden from catalogue");
        cliFlowTest();
        System.out.println("PASS: account, address, catalogue, cart, checkout/payment, orders, "
                           + "ratings/reviews, and manager flows");
    }

    private static Product testCatalogCartAndManagerInventory(
        StoreService service, Customer customer, UUID customerSession, Product product) {
        check(service.filterProducts("Stationery", null, 0, 1000, -1).stream()
                .anyMatch(matchedProduct -> matchedProduct.id.equals(product.id)),
            "category and price filters match");
        expect(IllegalArgumentException.class,
            () -> service.filterProducts("Missing", null, 0, 1000, -1));
        expect(IllegalArgumentException.class,
            () -> service.filterProducts(null, null, 0, 1000, 6));
        check(service.sortProducts(SortOption.PRICE_ASC).getFirst().priceMinor
                <= service.sortProducts(SortOption.PRICE_ASC).getLast().priceMinor,
            "price sort is ordered");

        service.setCartQuantity(customerSession, product.id, 1);
        service.removeFromCart(customerSession, product.id);
        service.addToCart(customerSession, product.id, 1);
        service.emptyCart(customerSession);
        expect(IllegalArgumentException.class,
            () -> service.removeFromCart(customerSession, product.id));
        Customer updatedCustomer = service.updateProfile(
            customerSession, "Updated Customer", "new@example.com", "5551234");
        check(updatedCustomer.name.equals("Updated Customer")
                && service.login("new@example.com", "newsecret1".toCharArray())
                    .id.equals(customer.id),
            "profile contact changes update the login index");
        expect(IllegalArgumentException.class,
            () -> service.updateProfile(customerSession, "", "lost@example.com", "5551234"));

        Product secondProduct =
            service.createProduct("manager", "Pencil", "HB", 100, 4, "Stationery", "Acme");
        Product soldOutProduct =
            service.createProduct("manager", "Sold out", "No stock", 25, 0, "Stationery");
        check(service.filterProducts(null, null, 0, 1000, -1, true).stream()
                .noneMatch(matchedProduct -> matchedProduct.id.equals(soldOutProduct.id)),
            "availability filter excludes out-of-stock products");
        expect(IllegalArgumentException.class,
            () -> service.filterProducts(null, null, 0, 1000, 0));
        check(service.filterProducts(null, "acme", 0, 1000, -1).stream()
                    .anyMatch(matchedProduct -> matchedProduct.id.equals(secondProduct.id))
                && service.filterProducts(null, "other", 0, 1000, -1).stream()
                    .noneMatch(matchedProduct -> matchedProduct.id.equals(secondProduct.id)),
            "brand filter applies");

        service.createCategory("manager", "Writing");
        service.editProduct("manager", secondProduct.id, "Pencil", "HB2", 150, 6, "Writing");
        check(service.productDetails(secondProduct.id).priceMinor == 150
                && service.productDetails(secondProduct.id).category.equals("Writing"),
            "manager edits product details and category");
        check(service.stockLevels("manager").get(secondProduct.id) == 6
                && service.stockHistory("manager", secondProduct.id).size() == 1
                && service.stockHistory("manager", secondProduct.id).getFirst().delta() == 2,
            "manager product edit audits its stock increase");
        service.editProduct("manager", secondProduct.id, "Pencil", "HB2", 150, 6, "Writing");
        check(service.stockHistory("manager", secondProduct.id).size() == 1,
            "unchanged stock does not create an audit entry");
        expect(SecurityException.class, () -> service.managerOrders("intruder", null));
        return secondProduct;
    }

    private static void testRatingsAndReviews(
        StoreService service, UUID customerSession, Product product, Product secondProduct) {
        Order paidOrder = makePaidOrder(service, customerSession, product);
        service.rateProduct(customerSession, product.id, 4);
        check(service.averageRating(product.id) == 4.0
                && service.filterProducts(null, null, 0, 1000, 4).stream()
                    .anyMatch(matchedProduct -> matchedProduct.id.equals(product.id))
                && service.sortProducts(SortOption.RATING).getFirst().id.equals(product.id),
            "a paid buyer can rate a product without writing a review");
        expect(IllegalStateException.class,
            () -> service.rateProduct(customerSession, secondProduct.id, 4));
        expect(IllegalArgumentException.class,
            () -> service.rateProduct(customerSession, product.id, 0));

        Review review = service.submitReview(customerSession, product.id, "Useful item", 5);
        expect(IllegalStateException.class,
            () -> service.submitReview(customerSession, product.id, "Duplicate", 4));
        check(service.approvedReviews(product.id).isEmpty(), "pending review is hidden");
        service.approveReview("manager", review.id());
        ReviewView publishedReview = service.approvedReviews(product.id).getFirst();
        check(publishedReview.productId().equals(product.id)
                && publishedReview.text().equals("Useful item") && publishedReview.rating() == 5
                && service.averageRating(product.id) == 5.0
                && service.filterProducts(null, null, 0, 1000, 5).stream()
                    .anyMatch(matchedProduct -> matchedProduct.id.equals(product.id)),
            "approved review is public and upserts its rating without duplicate averaging");
        expect(IllegalArgumentException.class,
            () -> service.submitReview(UUID.randomUUID(), product.id, "No", 5));
        check(service.managerOrders("manager", OrderStatus.PAID).stream()
                .anyMatch(order -> order.id.equals(paidOrder.id)),
            "manager filters orders by status");
    }

    private static void cliFlowTest() {
        StoreService service = new StoreService(Set.of("test-manager"));
        service.createCategory("test-manager", "CategoryOnly");
        Product product =
            service.createProduct("test-manager", "Demo item", "CLI test", 100, 4, "CategoryOnly");
        String input = String.join("\n", "6", "CategoryOnly", "CategoryOnly", "", "0",
            "999999999", "", "n",
            "PRICE_ASC", "1", "CLI Customer", "cli@example.com", "5559999",
            "password123", "3", "2", "cli@example.com", "password123", "5", "", "", "", "8",
            product.id.toString(), "2", "10", "Home", "CLI Customer", "12345678", "Country", "City",
            "Street", "00000", "11", "FAILED", "11", "SUCCESS", "17", product.id.toString(),
            "5", "12", "", "0", "");
        PrintStream original = System.out;
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(output));
            new StoreCli(service, new Scanner(input)).run();
        } finally {
            System.setOut(original);
        }
        String transcript = output.toString();
        check(transcript.contains("Registered and signed in")
                && transcript.contains("Demo item") && transcript.contains("Created unpaid order")
                && transcript.contains("Demo payment failed; order remains unpaid")
                && transcript.contains("Demo payment recorded") && transcript.contains("PAID")
                && transcript.contains("Rating saved"),
            "CLI registration, checkout, payment, and order history run end to end");
        check(service.productDetails(product.id).stock == 2, "CLI checkout updates inventory");
        String managerInput = String.join("\n", "15", "test-manager", "2", product.id.toString(),
            "1", "15", "test-manager", "8", product.id.toString(), "0", "");
        output.reset();
        try {
            System.setOut(new PrintStream(output));
            new StoreCli(service, new Scanner(managerInput)).run();
        } finally {
            System.setOut(original);
        }
        check(output.toString().contains("StockChange"),
            "CLI manager stock adjustment and audit-history lookup work end to end");
        check(service.productDetails(product.id).stock == 3
                && service.stockHistory("test-manager", product.id).size() == 1,
            "CLI manager adjustment is audited exactly once");
    }

    private static void testAddressState(StoreService service, UUID customerSession) {
        Address home = service.addAddress(customerSession,
            new Address("Home", "Test Customer", "12345678", "Country", "City", "Street", "00000"));
        service.selectDefaultAddress(customerSession, home);
        Address work = service.updateAddress(customerSession,
            new Address("Home", "Test Customer", "12345678", "Country", "City", "Street", "00000"),
            new Address("Work", "Test Customer", "12345678", "Country", "City", "Office", "00001"));
        check(service.viewProfile(customerSession).defaultAddress.equals(work),
            "editing default address preserves selection");
        service.deleteAddress(customerSession, new Address("Work", "Test Customer", "12345678",
            "Country", "City", "Office", "00001"));
        check(service.viewProfile(customerSession).defaultAddress == null,
            "deleting default address clears it");
        Address savedAddress = service.addAddress(customerSession,
            new Address(
                "Saved", "Test Customer", "12345678", "Country", "City", "Street", "00000"));
        expect(IllegalArgumentException.class,
            () -> service.updateAddress(customerSession, savedAddress, null));
        check(service.viewProfile(customerSession).addresses.contains(savedAddress),
            "a rejected null address update preserves the saved address");
        Customer exposedCustomer = service.viewProfile(customerSession);
        exposedCustomer.name = "Caller mutation";
        exposedCustomer.contact = new Contact("attacker@example.com", "9999999");
        exposedCustomer.addresses.clear();
        boolean contactUnchanged = service.login("test@example.com", "newsecret1".toCharArray())
            .id.equals(service.viewProfile(customerSession).id);
        check(service.viewProfile(customerSession).name.equals("Test Customer")
                && contactUnchanged
                && service.viewProfile(customerSession).addresses.contains(savedAddress),
            "mutating a returned customer cannot alter profile, contact index, or addresses");
    }

    private static Order makePaidOrder(StoreService service, UUID customerId, Product product) {
        service.addToCart(customerId, product.id, 1);
        Address address = new Address(
            "Review order", "Test Customer", "12345678", "Country", "City", "Street", "00000");
        service.addAddress(customerId, address);
        Order order = service.checkout(customerId, address);
        service.payDemo(customerId, order.id, PaymentStatus.SUCCESS);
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
