package shop.cli;

public final class StoreCli {
    private final ConsoleIO io;
    private final CustomerCliHandler customerHandler;
    private final ManagerCliHandler managerHandler;

    public StoreCli(
        ConsoleIO io,
        CustomerCliHandler customerHandler,
        ManagerCliHandler managerHandler
    ) {
        this.io = io;
        this.customerHandler = customerHandler;
        this.managerHandler = managerHandler;
    }

    public void run() {
        io.println("Online store demo (payment and manager authorization are simulated)");
        while (true) {
            io.println(
                "\n1 Register  2 Login  3 Logout  4 Profile  5 Edit profile  6 Products/search  7 "
                + "Product details  8 Cart/add  9 Cart edit  10 Checkout  11 Pay demo  12 Orders  "
                + "13 Review  14 Addresses  15 Manager tools  16 Password recovery  "
                + "17 Rate product  0 Exit");
            String choice = io.ask("> ");
            try {
                switch (choice) {
                    case "1" -> customerHandler.register();
                    case "2" -> customerHandler.login();
                    case "3" -> customerHandler.logout();
                    case "4" -> customerHandler.profile();
                    case "5" -> customerHandler.editProfile();
                    case "6" -> customerHandler.showProducts();
                    case "7" -> customerHandler.showProduct();
                    case "8" -> customerHandler.addToCart();
                    case "9" -> customerHandler.editCart();
                    case "10" -> customerHandler.checkout();
                    case "11" -> customerHandler.pay();
                    case "12" -> customerHandler.showOrders();
                    case "13" -> customerHandler.review();
                    case "14" -> customerHandler.addressTools();
                    case "15" -> managerHandler.handleManagerMenu();
                    case "16" -> customerHandler.passwordRecovery();
                    case "17" -> customerHandler.rateProduct();
                    case "0" -> {
                        return;
                    }
                    default -> io.println("Unknown command");
                }
            } catch (RuntimeException e) {
                io.println("Error: " + e.getMessage());
            }
        }
    }
}
