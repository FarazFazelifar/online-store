package shop.cli;

import java.util.Locale;
import shop.model.Order;
import shop.model.OrderStatus;
import shop.service.CatalogManagementService;
import shop.service.InventoryService;
import shop.service.ManagerOrderService;
import shop.service.ReviewModerationService;

public final class ManagerCliHandler {
    private final ConsoleIO io;
    private final CatalogManagementService catalogManagementService;
    private final InventoryService inventoryService;
    private final ManagerOrderService managerOrderService;
    private final ReviewModerationService reviewModerationService;

    public ManagerCliHandler(
        ConsoleIO io,
        CatalogManagementService catalogManagementService,
        InventoryService inventoryService,
        ManagerOrderService managerOrderService,
        ReviewModerationService reviewModerationService
    ) {
        this.io = io;
        this.catalogManagementService = catalogManagementService;
        this.inventoryService = inventoryService;
        this.managerOrderService = managerOrderService;
        this.reviewModerationService = reviewModerationService;
    }

    public void handleManagerMenu() {
        String key = io.ask("Demo manager key: ");
        switch (io.ask("1 Stock levels  2 Adjust stock  3 Filter orders  4 Create product  5 Edit "
            + "product  6 Disable product  7 Approve review  8 Stock audit "
            + "9 Create category: ")) {
            case "1" -> io.println(String.valueOf(inventoryService.stockLevels(key)));
            case "2" -> inventoryService.changeStock(
                key, io.uuid("Product UUID: "), io.integer("Stock delta: "));
            case "3" -> showManagerOrders(key);
            case "4" -> catalogManagementService.createProduct(
                key, io.ask("Name: "), io.ask("Description: "),
                io.longValue("Price in minor units: "), io.integer("Stock: "),
                io.ask("Category: "), io.imageUrls());
            case "5" -> catalogManagementService.editProduct(
                key, io.uuid("Product UUID: "), io.ask("Name: "),
                io.ask("Description: "), io.longValue("Price in minor units: "),
                io.integer("Stock: "), io.ask("Category: "), io.imageUrls());
            case "6" -> catalogManagementService.disableProduct(key, io.uuid("Product UUID: "));
            case "7" -> reviewModerationService.approveReview(key, io.uuid("Review UUID: "));
            case "8" -> io.println(
                String.valueOf(inventoryService.stockHistory(key, io.uuid("Product UUID: "))));
            case "9" -> catalogManagementService.createCategory(key, io.ask("Category name: "));
            default -> throw new IllegalArgumentException("unknown manager command");
        }
        io.println("Done");
    }

    private void showManagerOrders(String managerKey) {
        String status = io.ask("Status (blank, UNPAID, PAID): ");
        OrderStatus filter = status.isEmpty()
            ? null
            : OrderStatus.valueOf(status.toUpperCase(Locale.ROOT));
        for (Order order : managerOrderService.managerOrders(managerKey, filter)) {
            io.printf("%s | %s | %d minor units%n",
                order.getId(), order.getStatus(), order.getTotalMinor());
        }
    }
}
