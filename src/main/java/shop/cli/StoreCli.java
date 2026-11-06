package shop.cli;

import shop.model.Model.*;
import shop.service.StoreService;
import java.util.*;

public final class StoreCli {
    private final StoreService service;
    private final Scanner in;
    private UUID session;

    public StoreCli(StoreService service, Scanner in) {
        this.service = service;
        this.in = in;
    }

    public void run() {
        System.out.println("Online store demo (payment and manager authorization are simulated)");
        while (true) {
            System.out.println(
                "\n1 Register  2 Login  3 Logout  4 Profile  5 Edit profile  6 Products/search  7 "
                + "Product details  8 Cart/add  9 Cart edit  10 Checkout  11 Pay demo  12 Orders  "
                + "13 Review  14 Addresses  15 Manager tools  16 Password recovery  "
                + "17 Rate product  0 Exit");
            System.out.print("> ");
            String choice = in.nextLine().trim();
            try {
                switch (choice) {
                    case "1" -> register();
                    case "2" -> login();
                    case "3" -> logout();
                    case "4" -> profile();
                    case "5" -> editProfile();
                    case "6" -> showProducts();
                    case "7" -> showProduct();
                    case "8" -> addToCart();
                    case "9" -> editCart();
                    case "10" -> checkout();
                    case "11" -> pay();
                    case "12" -> showOrders();
                    case "13" -> review();
                    case "14" -> addressTools();
                    case "15" -> managerTools();
                    case "16" -> passwordRecovery();
                    case "17" -> rateProduct();
                    case "0" -> {
                        return;
                    }
                    default -> System.out.println("Unknown command");
                }
            } catch (RuntimeException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
    }

    private void register() {
        String name = ask("Name: ");
        String email = ask("Email (optional): ");
        String mobile = ask("Mobile (optional): ");
        char[] password = ask("Password (8+ chars): ").toCharArray();
        try {
            Customer customer = service.register(name, email, mobile, password);
            String contact = !customer.contact.email().isEmpty() ? customer.contact.email()
                                                                 : customer.contact.mobile();
            session = service.loginSession(contact, password);
            System.out.println("Registered and signed in as " + customer.name);
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private void login() {
        String contact = ask("Email or mobile: ");
        char[] password = ask("Password: ").toCharArray();
        try {
            session = service.loginSession(contact, password);
            System.out.println("Signed in");
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private void logout() {
        service.logout(requireSession());
        session = null;
        System.out.println("Signed out");
    }

    private void profile() {
        Customer customer = service.viewProfile(requireSession());
        System.out.printf("%s | %s | %s%n", customer.name, customer.contact.email(),
            customer.contact.mobile());
        for (int i = 0; i < customer.addresses.size(); i++) {
            System.out.printf("%d: %s, %s, %s%s%n", i + 1, customer.addresses.get(i).title(),
                customer.addresses.get(i).city(), customer.addresses.get(i).street(),
                customer.addresses.get(i).equals(customer.defaultAddress) ? " (default)" : "");
        }
    }

    private void editProfile() {
        Customer customer = service.viewProfile(requireSession());
        String name = ask("Name [" + customer.name + "]: ");
        String email = ask("Email [" + customer.contact.email() + "] (blank to keep): ");
        String mobile = ask("Mobile [" + customer.contact.mobile() + "] (blank to keep): ");
        service.updateProfile(session, name.isBlank() ? customer.name : name,
            email.isBlank() ? customer.contact.email() : email,
            mobile.isBlank() ? customer.contact.mobile() : mobile);
        System.out.println("Profile updated");
    }

    private String ask(String prompt) {
        System.out.print(prompt);
        return in.nextLine().trim();
    }

    private void showProducts() {
        String term = ask("Search term (blank for all): ");
        String category = ask("Category (blank for all): ");
        List<Product> products = term.isEmpty() ? service.products() : service.searchProducts(term);
        String brand = ask("Brand filter (blank for all): ");
        long minPrice = Long.parseLong(ask("Minimum price (minor units): "));
        long maxPrice = Long.parseLong(ask("Maximum price (minor units): "));
        String ratingInput = ask("Minimum rating 1-5 (blank for any): ");
        int minRating = ratingInput.isEmpty() ? -1 : Integer.parseInt(ratingInput);
        boolean availableOnly = ask("In stock only? (y/N): ").equalsIgnoreCase("y");
        Set<UUID> selectedIds = new HashSet<>();
        products.forEach(product -> selectedIds.add(product.id));
        String categoryFilter = category.isEmpty() ? null : category;
        products = service.filterProducts(categoryFilter, brand, minPrice, maxPrice, minRating,
                          availableOnly)
                       .stream().filter(product -> selectedIds.contains(product.id)).toList();
        String sort = ask("Sort (blank, PRICE_ASC, PRICE_DESC, NEWEST, POPULARITY, RATING): ");
        if (!sort.isEmpty()) {
            Set<UUID> filteredIds = new HashSet<>();
            products.forEach(product -> filteredIds.add(product.id));
            products = service.sortProducts(SortOption.valueOf(sort.toUpperCase(Locale.ROOT)))
                .stream().filter(product -> filteredIds.contains(product.id)).toList();
        }
        if (products.isEmpty()) {
            System.out.println("No products");
        }
        for (Product product : products) {
            printProduct(product);
        }
        System.out.println(
            "Categories: " + service.categories().stream()
                .map(categoryEntry -> categoryEntry.name).toList());
    }

    private void showProduct() {
        Product product = service.productDetails(uuid("Product UUID: "));
        printProduct(product);
        System.out.printf("Average buyer rating: %.1f/5 | Images: %s%n",
            service.averageRating(product.id),
            product.imageUrls.isEmpty() ? "none supplied" : product.imageUrls);
        for (ReviewView review : service.approvedReviews(product.id)) {
            System.out.printf("Review %d/5: %s%n", review.rating(), review.text());
        }
    }

    private void addToCart() {
        service.addToCart(requireSession(), uuid("Product UUID: "), integer("Quantity: "));
        System.out.println("Added");
    }

    private void editCart() {
        Cart cart = service.cart(requireSession());
        System.out.println("Items: " + cart.quantities + " | total: " + cart.total(productsById())
            + " minor units");
        switch (ask("1 Set quantity  2 Remove item  3 Empty cart: ")) {
            case "1" ->
                service.setCartQuantity(session, uuid("Product UUID: "), integer("Quantity: "));
            case "2" -> service.removeFromCart(session, uuid("Product UUID: "));
            case "3" -> service.emptyCart(session);
            default -> throw new IllegalArgumentException("unknown cart command");
        }
    }

    private void checkout() {
        Customer customer = service.viewProfile(requireSession());
        Address address;
        if (customer.addresses.isEmpty()) {
            address = new Address(ask("Address title: "), ask("Recipient: "), ask("Phone: "),
                ask("Country: "), ask("City: "), ask("Street: "), ask("Postal code: "));
            service.addAddress(session, address);
            service.selectDefaultAddress(session, address);
        } else if (customer.addresses.size() == 1) {
            address = customer.addresses.get(0);
        } else {
            for (int i = 0; i < customer.addresses.size(); i++) {
                Address saved = customer.addresses.get(i);
                System.out.printf("%d: %s, %s, %s%s%n", i + 1, saved.title(), saved.city(),
                    saved.street(), saved.equals(customer.defaultAddress) ? " (default)" : "");
            }
            address = addressAt(customer, integer("Shipping address number: "));
        }
        Order order = service.checkout(session, address);
        System.out.println(
            "Created unpaid order " + order.id + " total " + order.totalMinor + " minor units");
    }

    private void pay() {
        Order order = service.orders(requireSession())
                          .stream()
                          .filter(candidate -> candidate.status == OrderStatus.UNPAID)
                          .reduce((firstOrder, laterOrder) -> laterOrder)
                          .orElseThrow(() -> new IllegalStateException("no unpaid order"));
        PaymentStatus status = PaymentStatus.valueOf(
            ask("Simulated gateway result (SUCCESS/FAILED): ").toUpperCase(Locale.ROOT));
        service.payDemo(session, order.id, status);
        System.out.println(status == PaymentStatus.SUCCESS
            ? "Demo payment recorded; order is paid" : "Demo payment failed; order remains unpaid");
    }

    private void showOrders() {
        for (Order order : service.orders(requireSession())) {
            System.out.printf(
                "%s | %s | %d minor units%n", order.id, order.status, order.totalMinor);
        }
        String selected = ask("Order UUID for details (blank to skip): ");
        if (selected.isEmpty()) {
            return;
        }
        Order order = service.orderDetails(session, UUID.fromString(selected));
        System.out.printf("Ship to %s, %s, %s%n", order.shippingAddress.recipient(),
            order.shippingAddress.city(), order.shippingAddress.street());
        for (OrderLine line : order.lines) {
            System.out.printf("%s × %d | %d minor units each%n", line.productName(),
                line.quantity(), line.unitPriceMinor());
        }
    }

    private void review() {
        Review review = service.submitReview(
            requireSession(), uuid("Product UUID: "), ask("Review: "), integer("Rating (1-5): "));
        System.out.println("Review submitted for manager approval: " + review.id());
    }

    private void rateProduct() {
        service.rateProduct(requireSession(), uuid("Product UUID: "), integer("Rating (1-5): "));
        System.out.println("Rating saved");
    }

    private void addressTools() {
        Customer customer = service.viewProfile(requireSession());
        for (int i = 0; i < customer.addresses.size(); i++) {
            System.out.printf("%d: %s, %s, %s%s%n", i + 1, customer.addresses.get(i).title(),
                customer.addresses.get(i).city(), customer.addresses.get(i).street(),
                customer.addresses.get(i).equals(customer.defaultAddress) ? " (default)" : "");
        }
        switch (ask("1 Add  2 Select default  3 Edit  4 Delete: ")) {
            case "1" -> service.addAddress(session, readAddress());
            case "2" ->
                service.selectDefaultAddress(
                    session, addressAt(customer, integer("Address number: ")));
            case "3" -> {
                Address old = addressAt(customer, integer("Address number: "));
                service.updateAddress(session, old, readAddress());
            }
            case "4" ->
                service.deleteAddress(session, addressAt(customer, integer("Address number: ")));
            default -> throw new IllegalArgumentException("unknown address command");
        }
        System.out.println("Address updated");
    }

    private Address readAddress() {
        return new Address(ask("Title: "), ask("Recipient: "), ask("Phone: "), ask("Country: "),
            ask("City: "), ask("Street: "), ask("Postal code: "));
    }

    private Address addressAt(Customer customer, int number) {
        if (number < 1 || number > customer.addresses.size()) {
            throw new IllegalArgumentException("address number is out of range");
        }
        return customer.addresses.get(number - 1);
    }

    private void managerTools() {
        String key = ask("Demo manager key: ");
        switch (ask("1 Stock levels  2 Adjust stock  3 Filter orders  4 Create product  5 Edit "
                    + "product  6 Disable product  7 Approve review  8 Stock audit "
                    + "9 Create category: ")) {
            case "1" -> showStockLevels(key);
            case "2" -> adjustStock(key);
            case "3" -> showManagerOrders(key);
            case "4" -> createProduct(key);
            case "5" -> editProduct(key);
            case "6" -> service.disableProduct(key, uuid("Product UUID: "));
            case "7" -> service.approveReview(key, uuid("Review UUID: "));
            case "8" -> showStockHistory(key);
            case "9" -> createCategory(key);
            default -> throw new IllegalArgumentException("unknown manager command");
        }
        System.out.println("Done");
    }

    private void showStockLevels(String managerKey) {
        System.out.println(service.stockLevels(managerKey));
    }

    private void adjustStock(String managerKey) {
        service.changeStock(managerKey, uuid("Product UUID: "), integer("Stock delta: "));
    }

    private void showManagerOrders(String managerKey) {
        String status = ask("Status (blank, UNPAID, PAID): ");
        OrderStatus filter =
            status.isEmpty() ? null : OrderStatus.valueOf(status.toUpperCase(Locale.ROOT));
        for (Order order : service.managerOrders(managerKey, filter)) {
            System.out.printf("%s | %s | %d minor units%n", order.id, order.status,
                order.totalMinor);
        }
    }

    private void createProduct(String managerKey) {
        service.createProduct(managerKey, ask("Name: "), ask("Description: "),
            Long.parseLong(ask("Price in minor units: ")), integer("Stock: "),
            ask("Category: "), imageUrls());
    }

    private void editProduct(String managerKey) {
        service.editProduct(managerKey, uuid("Product UUID: "), ask("Name: "),
            ask("Description: "), Long.parseLong(ask("Price in minor units: ")),
            integer("Stock: "), ask("Category: "), imageUrls());
    }

    private void showStockHistory(String managerKey) {
        System.out.println(service.stockHistory(managerKey, uuid("Product UUID: ")));
    }

    private void createCategory(String managerKey) {
        service.createCategory(managerKey, ask("Category name: "));
    }

    private void passwordRecovery() {
        String contact = ask("Registered email or mobile: ");
        ResetChallenge challenge = service.requestPasswordReset(contact);
        System.out.println("Local demo verification code for " + challenge.destination() + ": "
            + challenge.demoCode());
        UUID resetToken =
            service.verifyPasswordResetContact(challenge.id(), ask("Verification code: "));
        char[] password = ask("New password (8+ chars): ").toCharArray();
        try {
            service.resetPassword(resetToken, password);
            System.out.println("Password reset after contact verification");
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    private UUID requireSession() {
        if (session == null) {
            throw new IllegalStateException("sign in first");
        }
        return session;
    }

    private UUID uuid(String prompt) {
        return UUID.fromString(ask(prompt));
    }
    private int integer(String prompt) {
        return Integer.parseInt(ask(prompt));
    }
    private List<String> imageUrls() {
        String input = ask("Image URLs (comma-separated, blank for none): ");
        return input.isBlank() ? List.of() : Arrays.stream(input.split(","))
            .map(String::trim).toList();
    }
    private void printProduct(Product product) {
        System.out.printf("%s | %s | %s | %d minor units | stock %d%n", product.id,
            product.name, product.category, product.priceMinor, product.stock);
    }
    private Map<UUID, Product> productsById() {
        Map<UUID, Product> result = new HashMap<>();
        for (Product product : service.products()) {
            result.put(product.id, product);
        }
        return result;
    }
}
