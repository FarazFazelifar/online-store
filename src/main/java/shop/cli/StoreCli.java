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
                + "13 Review  14 Addresses  15 Manager tools  16 Password recovery  0 Exit");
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
        String name = ask("Name: "), email = ask("Email (optional): "),
               mobile = ask("Mobile (optional): ");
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
        Customer c = service.viewProfile(requireSession());
        System.out.printf("%s | %s | %s%n", c.name, c.contact.email(), c.contact.mobile());
        for (int i = 0; i < c.addresses.size(); i++)
            System.out.printf("%d: %s, %s, %s%s%n", i + 1, c.addresses.get(i).title(),
                c.addresses.get(i).city(), c.addresses.get(i).street(),
                c.addresses.get(i).equals(c.defaultAddress) ? " (default)" : "");
    }

    private void editProfile() {
        Customer c = service.viewProfile(requireSession());
        String name = ask("Name [" + c.name + "]: ");
        String email = ask("Email [" + c.contact.email() + "] (blank to keep): ");
        String mobile = ask("Mobile [" + c.contact.mobile() + "] (blank to keep): ");
        service.updateProfile(session, name.isBlank() ? c.name : name,
            email.isBlank() ? c.contact.email() : email,
            mobile.isBlank() ? c.contact.mobile() : mobile);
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
        if (!category.isEmpty()) {
            Category selected = service.categories().stream()
                                    .filter(c -> c.name.equalsIgnoreCase(category))
                                    .findFirst()
                                    .orElseThrow(
                                        () -> new IllegalArgumentException("category unavailable"));
            products = service.productsInCategory(selected.id);
            if (!term.isEmpty())
                products = products.stream().filter(p -> (p.name + " " + p.description)
                    .toLowerCase(Locale.ROOT).contains(term.toLowerCase(Locale.ROOT))).toList();
        }
        String brand = ask("Brand filter (blank for all): ");
        long minPrice = Long.parseLong(ask("Minimum price (minor units): "));
        long maxPrice = Long.parseLong(ask("Maximum price (minor units): "));
        String ratingInput = ask("Minimum rating 1-5 (blank for any): ");
        int minRating = ratingInput.isEmpty() ? -1 : Integer.parseInt(ratingInput);
        boolean availableOnly = ask("In stock only? (y/N): ").equalsIgnoreCase("y");
        Set<UUID> selectedIds = new HashSet<>();
        products.forEach(p -> selectedIds.add(p.id));
        String categoryFilter = category.isEmpty() ? null : category;
        products = service.filterProducts(categoryFilter, brand, minPrice, maxPrice, minRating,
                          availableOnly)
                       .stream().filter(p -> selectedIds.contains(p.id)).toList();
        String sort = ask("Sort (blank, PRICE_ASC, PRICE_DESC, NEWEST, POPULARITY, RATING): ");
        if (!sort.isEmpty()) {
            Set<UUID> filteredIds = new HashSet<>();
            products.forEach(p -> filteredIds.add(p.id));
            products = service.sortProducts(SortOption.valueOf(sort.toUpperCase(Locale.ROOT)))
                .stream().filter(p -> filteredIds.contains(p.id)).toList();
        }
        if (products.isEmpty())
            System.out.println("No products");
        for (Product p : products) printProduct(p);
        System.out.println(
            "Categories: " + service.categories().stream().map(c -> c.name).toList());
    }

    private void showProduct() {
        Product p = service.productDetails(uuid("Product UUID: "));
        printProduct(p);
        System.out.printf("Average approved rating: %.1f/5 | Images: %s%n",
            service.averageRating(p.id), p.imageUrls.isEmpty() ? "none supplied" : p.imageUrls);
        for (ReviewView r : service.approvedReviews(p.id))
            System.out.printf("Review %d/5: %s%n", r.rating(), r.text());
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
                          .filter(o -> o.status == OrderStatus.UNPAID)
                          .reduce((a, b) -> b)
                          .orElseThrow(() -> new IllegalStateException("no unpaid order"));
        PaymentStatus status = PaymentStatus.valueOf(
            ask("Simulated gateway result (SUCCESS/FAILED): ").toUpperCase(Locale.ROOT));
        service.payDemo(session, order.id, status);
        System.out.println(status == PaymentStatus.SUCCESS
            ? "Demo payment recorded; order is paid" : "Demo payment failed; order remains unpaid");
    }

    private void showOrders() {
        for (Order order : service.orders(requireSession()))
            System.out.printf(
                "%s | %s | %d minor units%n", order.id, order.status, order.totalMinor);
        String selected = ask("Order UUID for details (blank to skip): ");
        if (selected.isEmpty())
            return;
        Order order = service.orderDetails(session, UUID.fromString(selected));
        System.out.printf("Ship to %s, %s, %s%n", order.shippingAddress.recipient(),
            order.shippingAddress.city(), order.shippingAddress.street());
        for (OrderLine line : order.lines)
            System.out.printf("%s × %d | %d minor units each%n", line.productName(),
                line.quantity(), line.unitPriceMinor());
    }

    private void review() {
        Review review = service.submitReview(
            requireSession(), uuid("Product UUID: "), ask("Review: "), integer("Rating (1-5): "));
        System.out.println("Review submitted for manager approval: " + review.id());
    }

    private void addressTools() {
        Customer customer = service.viewProfile(requireSession());
        for (int i = 0; i < customer.addresses.size(); i++)
            System.out.printf("%d: %s, %s, %s%s%n", i + 1, customer.addresses.get(i).title(),
                customer.addresses.get(i).city(), customer.addresses.get(i).street(),
                customer.addresses.get(i).equals(customer.defaultAddress) ? " (default)" : "");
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
        if (number < 1 || number > customer.addresses.size())
            throw new IllegalArgumentException("address number is out of range");
        return customer.addresses.get(number - 1);
    }

    private void managerTools() {
        String key = ask("Demo manager key: ");
        switch (ask("1 Stock levels  2 Adjust stock  3 Filter orders  4 Create product  5 Edit "
                    + "product  6 Disable product  7 Approve review  8 Stock audit "
                    + "9 Create category: ")) {
            case "9" -> service.createCategory(key, ask("Category name: "));
            case "1" -> System.out.println(service.stockLevels(key));
            case "2" -> service.changeStock(key, uuid("Product UUID: "), integer("Stock delta: "));
            case "8" -> System.out.println(service.stockHistory(key, uuid("Product UUID: ")));
            case "3" -> {
                String status = ask("Status (blank, UNPAID, PAID): ");
                OrderStatus filter =
                    status.isEmpty() ? null : OrderStatus.valueOf(status.toUpperCase(Locale.ROOT));
                for (Order o : service.managerOrders(key, filter))
                    System.out.printf("%s | %s | %d minor units%n", o.id, o.status, o.totalMinor);
            }
            case "4" ->
                service.createProduct(key, ask("Name: "), ask("Description: "),
                    Long.parseLong(ask("Price in minor units: ")), integer("Stock: "),
                    ask("Category: "), imageUrls());
            case "5" ->
                service.editProduct(key, uuid("Product UUID: "), ask("Name: "),
                    ask("Description: "), Long.parseLong(ask("Price in minor units: ")),
                    integer("Stock: "), ask("Category: "), imageUrls());
            case "6" -> service.disableProduct(key, uuid("Product UUID: "));
            case "7" -> service.approveReview(key, uuid("Review UUID: "));
            default -> throw new IllegalArgumentException("unknown manager command");
        }
        System.out.println("Done");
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
        if (session == null)
            throw new IllegalStateException("sign in first");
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
    private void printProduct(Product p) {
        System.out.printf("%s | %s | %s | %d minor units | stock %d%n", p.id, p.name, p.category,
            p.priceMinor, p.stock);
    }
    private Map<UUID, Product> productsById() {
        Map<UUID, Product> result = new HashMap<>();
        for (Product product : service.products()) result.put(product.id, product);
        return result;
    }
}
