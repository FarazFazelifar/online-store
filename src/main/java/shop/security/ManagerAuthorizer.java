package shop.security;

import java.util.UUID;

public interface ManagerAuthorizer {
    UUID requireManagerId(String managerKey);
}
