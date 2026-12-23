package shop.security;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class KeySetManagerAuthorizer implements ManagerAuthorizer {
    private final Map<String, UUID> managerIds = new HashMap<>();

    public KeySetManagerAuthorizer(Set<String> managerKeys) {
        for (String key : managerKeys) {
            managerIds.put(key, UUID.randomUUID());
        }
    }

    @Override
    public UUID requireManagerId(String managerKey) {
        UUID managerId = managerIds.get(managerKey);
        if (managerId == null) {
            throw new SecurityException("manager authorization required");
        }
        return managerId;
    }
}
