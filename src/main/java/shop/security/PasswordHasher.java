package shop.security;

public interface PasswordHasher {
    String hash(char[] password);
    boolean verify(char[] password, String storedHash);
}
