package shop.model;

import java.util.List;

public record Address(
    String title,
    String recipient,
    String phone,
    String country,
    String city,
    String street,
    String postalCode
) {
    public Address {
        for (String value : List.of(title, recipient, phone, country, city, street, postalCode)) {
            if (ValidationUtils.clean(value).isEmpty()) {
                throw new IllegalArgumentException("address fields are required");
            }
        }
    }
}
