package shop.cli;

import java.io.PrintStream;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;
import java.util.UUID;
import shop.model.Address;
import shop.model.Customer;
import shop.model.Product;

public final class ConsoleIO {
    private final Scanner in;
    private final PrintStream out;

    public ConsoleIO(Scanner in, PrintStream out) {
        this.in = in;
        this.out = out;
    }

    public String ask(String prompt) {
        out.print(prompt);
        return in.nextLine().trim();
    }

    public void println(String line) {
        out.println(line);
    }

    public void printf(String format, Object... args) {
        out.printf(format, args);
    }

    public UUID uuid(String prompt) {
        return UUID.fromString(ask(prompt));
    }

    public int integer(String prompt) {
        return Integer.parseInt(ask(prompt));
    }

    public long longValue(String prompt) {
        return Long.parseLong(ask(prompt));
    }

    public Address readAddress() {
        return new Address(
            ask("Title: "),
            ask("Recipient: "),
            ask("Phone: "),
            ask("Country: "),
            ask("City: "),
            ask("Street: "),
            ask("Postal code: "));
    }

    public Address addressAt(Customer customer, int number) {
        List<Address> addresses = customer.getAddresses();
        if (number < 1 || number > addresses.size()) {
            throw new IllegalArgumentException("address number is out of range");
        }
        return addresses.get(number - 1);
    }

    public List<String> imageUrls() {
        String input = ask("Image URLs (comma-separated, blank for none): ");
        return input.isBlank()
            ? List.of()
            : Arrays.stream(input.split(",")).map(String::trim).toList();
    }

    public void printProduct(Product product) {
        printf("%s | %s | %s | %d minor units | stock %d%n",
            product.getId(), product.getName(), product.getCategory(),
            product.getPriceMinor(), product.getStock());
    }

    public void printAddresses(Customer customer) {
        List<Address> addresses = customer.getAddresses();
        for (int i = 0; i < addresses.size(); i++) {
            Address addr = addresses.get(i);
            printf("%d: %s, %s, %s%s%n", i + 1, addr.title(), addr.city(), addr.street(),
                addr.equals(customer.getDefaultAddress()) ? " (default)" : "");
        }
    }
}
