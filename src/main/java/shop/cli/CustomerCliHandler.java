package shop.cli;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import shop.model.Address;
import shop.model.Cart;
import shop.model.Category;
import shop.model.Customer;
import shop.model.Order;
import shop.model.OrderLine;
import shop.model.OrderStatus;
import shop.model.PaymentStatus;
import shop.model.Product;
import shop.model.ResetChallenge;
import shop.model.Review;
import shop.model.ReviewView;
import shop.model.SortOption;
import shop.service.AuthService;
import shop.service.CartService;
import shop.service.CatalogQueryService;
import shop.service.CustomerOrderService;
import shop.service.CustomerProfileService;
import shop.service.CustomerReviewService;
import shop.service.PaymentService;

public final class CustomerCliHandler {
    private final ConsoleIO io;
    private final AuthService authService;
    private final CustomerProfileService profileService;
    private final CatalogQueryService catalogQueryService;
    private final CartService cartService;
    private final CustomerOrderService orderService;
    private final PaymentService paymentService;
    private final CustomerReviewService reviewService;
    private UUID session;

    public CustomerCliHandler(
        ConsoleIO io,
        AuthService authService,
        CustomerProfileService profileService,
        CatalogQueryService catalogQueryService,
        CartService cartService,
        CustomerOrderService orderService,
        PaymentService paymentService,
        CustomerReviewService reviewService
    ) {
        this.io = io;
        this.authService = authService;
        this.profileService = profileService;
        this.catalogQueryService = catalogQueryService;
        this.cartService = cartService;
        this.orderService = orderService;
        this.paymentService = paymentService;
        this.reviewService = reviewService;
    }

    public void register() {
        String name = io.ask("Name: ");
        String email = io.ask("Email (optional): ");
        String mobile = io.ask("Mobile (optional): ");
        char[] password = io.ask("Password (8+ chars): ").toCharArray();
        try {
            Customer customer = authService.register(name, email, mobile, password);
            String contact = !customer.getContact().email().isEmpty()
                ? customer.getContact().email()
                : customer.getContact().mobile();
            session = authService.loginSession(contact, password);
            io.println("Registered and signed in as " + customer.getName());
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    public void login() {
        String contact = io.ask("Email or mobile: ");
        char[] password = io.ask("Password: ").toCharArray();
        try {
            session = authService.loginSession(contact, password);
            io.println("Signed in");
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    public void logout() {
        authService.logout(requireSession());
        session = null;
        io.println("Signed out");
    }

    public void profile() {
        Customer customer = profileService.viewProfile(requireSession());
        io.printf("%s | %s | %s%n",
            customer.getName(), customer.getContact().email(), customer.getContact().mobile());
        io.printAddresses(customer);
    }

    public void editProfile() {
        Customer customer = profileService.viewProfile(requireSession());
        String name = io.ask("Name [" + customer.getName() + "]: ");
        String email = io.ask("Email [" + customer.getContact().email() + "] (blank to keep): ");
        String mobile = io.ask(
            "Mobile [" + customer.getContact().mobile() + "] (blank to keep): ");
        profileService.updateProfile(
            session,
            name.isBlank() ? customer.getName() : name,
            email.isBlank() ? customer.getContact().email() : email,
            mobile.isBlank() ? customer.getContact().mobile() : mobile);
        io.println("Profile updated");
    }

    public void showProducts() {
        String term = io.ask("Search term (blank for all): ");
        String category = io.ask("Category (blank for all): ");
        List<Product> products = term.isEmpty()
            ? catalogQueryService.products()
            : catalogQueryService.searchProducts(term);
        String brand = io.ask("Brand filter (blank for all): ");
        long minPrice = io.longValue("Minimum price (minor units): ");
        long maxPrice = io.longValue("Maximum price (minor units): ");
        String ratingInput = io.ask("Minimum rating 1-5 (blank for any): ");
        int minRating = ratingInput.isEmpty() ? -1 : Integer.parseInt(ratingInput);
        boolean availableOnly = io.ask("In stock only? (y/N): ").equalsIgnoreCase("y");
        Set<UUID> selectedIds = new HashSet<>();
        products.forEach(product -> selectedIds.add(product.getId()));
        String categoryFilter = category.isEmpty() ? null : category;
        products = catalogQueryService
            .filterProducts(categoryFilter, brand, minPrice, maxPrice, minRating, availableOnly)
            .stream()
            .filter(product -> selectedIds.contains(product.getId()))
            .toList();
        String sort = io.ask("Sort (blank, PRICE_ASC, PRICE_DESC, NEWEST, POPULARITY, RATING): ");
        if (!sort.isEmpty()) {
            Set<UUID> filteredIds = new HashSet<>();
            products.forEach(product -> filteredIds.add(product.getId()));
            products = catalogQueryService
                .sortProducts(SortOption.valueOf(sort.toUpperCase(Locale.ROOT)))
                .stream()
                .filter(product -> filteredIds.contains(product.getId()))
                .toList();
        }
        if (products.isEmpty()) {
            io.println("No products");
        }
        for (Product product : products) {
            io.printProduct(product);
        }
        io.println("Categories: " + catalogQueryService.categories().stream()
            .map(Category::getName).toList());
    }

    public void showProduct() {
        Product product = catalogQueryService.productDetails(io.uuid("Product UUID: "));
        io.printProduct(product);
        io.printf("Average buyer rating: %.1f/5 | Images: %s%n",
            reviewService.averageRating(product.getId()),
            product.getImageUrls().isEmpty() ? "none supplied" : product.getImageUrls());
        for (ReviewView review : reviewService.approvedReviews(product.getId())) {
            io.printf("Review %d/5: %s%n", review.rating(), review.text());
        }
    }

    public void addToCart() {
        cartService.addToCart(requireSession(), io.uuid("Product UUID: "), io.integer("Quantity: "));
        io.println("Added");
    }

    public void editCart() {
        Cart cart = cartService.cart(requireSession());
        io.println("Items: " + cart.getQuantities()
            + " | total: " + cart.total(productsById()) + " minor units");
        switch (io.ask("1 Set quantity  2 Remove item  3 Empty cart: ")) {
            case "1" -> cartService.setCartQuantity(
                session, io.uuid("Product UUID: "), io.integer("Quantity: "));
            case "2" -> cartService.removeFromCart(session, io.uuid("Product UUID: "));
            case "3" -> cartService.emptyCart(session);
            default -> throw new IllegalArgumentException("unknown cart command");
        }
    }

    public void checkout() {
        Customer customer = profileService.viewProfile(requireSession());
        List<Address> addresses = customer.getAddresses();
        Address address;
        if (addresses.isEmpty()) {
            address = new Address(
                io.ask("Address title: "), io.ask("Recipient: "), io.ask("Phone: "),
                io.ask("Country: "), io.ask("City: "), io.ask("Street: "),
                io.ask("Postal code: "));
            profileService.addAddress(session, address);
            profileService.selectDefaultAddress(session, address);
        } else if (addresses.size() == 1) {
            address = addresses.getFirst();
        } else {
            io.printAddresses(customer);
            address = io.addressAt(customer, io.integer("Shipping address number: "));
        }
        Order order = orderService.checkout(session, address);
        io.println("Created unpaid order " + order.getId()
            + " total " + order.getTotalMinor() + " minor units");
    }

    public void pay() {
        Order order = orderService.orders(requireSession())
            .stream()
            .filter(candidate -> candidate.getStatus() == OrderStatus.UNPAID)
            .reduce((firstOrder, laterOrder) -> laterOrder)
            .orElseThrow(() -> new IllegalStateException("no unpaid order"));
        PaymentStatus status = PaymentStatus.valueOf(
            io.ask("Simulated gateway result (SUCCESS/FAILED): ").toUpperCase(Locale.ROOT));
        paymentService.payDemo(session, order.getId(), status);
        io.println(status == PaymentStatus.SUCCESS
            ? "Demo payment recorded; order is paid"
            : "Demo payment failed; order remains unpaid");
    }

    public void showOrders() {
        for (Order order : orderService.orders(requireSession())) {
            io.printf("%s | %s | %d minor units%n",
                order.getId(), order.getStatus(), order.getTotalMinor());
        }
        String selected = io.ask("Order UUID for details (blank to skip): ");
        if (selected.isEmpty()) {
            return;
        }
        Order order = orderService.orderDetails(session, UUID.fromString(selected));
        io.printf("Ship to %s, %s, %s%n",
            order.getShippingAddress().recipient(),
            order.getShippingAddress().city(),
            order.getShippingAddress().street());
        for (OrderLine line : order.getLines()) {
            io.printf("%s × %d | %d minor units each%n",
                line.productName(), line.quantity(), line.unitPriceMinor());
        }
    }

    public void review() {
        Review review = reviewService.submitReview(
            requireSession(), io.uuid("Product UUID: "),
            io.ask("Review: "), io.integer("Rating (1-5): "));
        io.println("Review submitted for manager approval: " + review.id());
    }

    public void rateProduct() {
        reviewService.rateProduct(
            requireSession(), io.uuid("Product UUID: "), io.integer("Rating (1-5): "));
        io.println("Rating saved");
    }

    public void addressTools() {
        Customer customer = profileService.viewProfile(requireSession());
        io.printAddresses(customer);
        switch (io.ask("1 Add  2 Select default  3 Edit  4 Delete: ")) {
            case "1" -> profileService.addAddress(session, io.readAddress());
            case "2" -> profileService.selectDefaultAddress(
                session, io.addressAt(customer, io.integer("Address number: ")));
            case "3" -> {
                Address old = io.addressAt(customer, io.integer("Address number: "));
                profileService.updateAddress(session, old, io.readAddress());
            }
            case "4" -> profileService.deleteAddress(
                session, io.addressAt(customer, io.integer("Address number: ")));
            default -> throw new IllegalArgumentException("unknown address command");
        }
        io.println("Address updated");
    }

    public void passwordRecovery() {
        String contact = io.ask("Registered email or mobile: ");
        ResetChallenge challenge = authService.requestPasswordReset(contact);
        io.println("Local demo verification code for " + challenge.destination() + ": "
            + challenge.demoCode());
        UUID resetToken = authService.verifyPasswordResetContact(
            challenge.id(), io.ask("Verification code: "));
        char[] password = io.ask("New password (8+ chars): ").toCharArray();
        try {
            authService.resetPassword(resetToken, password);
            io.println("Password reset after contact verification");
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

    private Map<UUID, Product> productsById() {
        Map<UUID, Product> result = new HashMap<>();
        for (Product product : catalogQueryService.products()) {
            result.put(product.getId(), product);
        }
        return result;
    }
}
