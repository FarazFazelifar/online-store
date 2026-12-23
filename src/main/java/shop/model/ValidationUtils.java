package shop.model;

public final class ValidationUtils {
    private ValidationUtils() {}

    public static String clean(String value) {
        return value == null ? "" : value.trim();
    }

    public static String required(String value, String field) {
        String result = clean(value);
        if (result.isEmpty()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return result;
    }
}
