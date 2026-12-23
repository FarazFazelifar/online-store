package shop.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public record Contact(String email, String mobile) {
    public Contact {
        email = ValidationUtils.clean(email);
        mobile = ValidationUtils.clean(mobile);
        if (!email.isEmpty() && !email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
            throw new IllegalArgumentException("email format is invalid");
        }
        if (email.isEmpty() && mobile.isEmpty()) {
            throw new IllegalArgumentException("email or mobile required");
        }
    }

    public String key() {
        return !email.isEmpty() ? "e:" + email.toLowerCase(Locale.ROOT) : "m:" + mobile;
    }

    public List<String> lookupKeys() {
        List<String> keys = new ArrayList<>();
        if (!email.isEmpty()) {
            keys.add("e:" + email.toLowerCase(Locale.ROOT));
        }
        if (!mobile.isEmpty()) {
            keys.add("m:" + mobile);
        }
        return List.copyOf(keys);
    }

    public static String normalizeLookupKey(String rawContact) {
        String value = ValidationUtils.required(rawContact, "contact");
        if (value.startsWith("e:") || value.startsWith("m:")) {
            return value.toLowerCase(Locale.ROOT);
        }
        return value.contains("@") ? "e:" + value.toLowerCase(Locale.ROOT) : "m:" + value;
    }
}
