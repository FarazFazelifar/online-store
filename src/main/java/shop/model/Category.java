package shop.model;

import java.util.UUID;

public final class Category implements Snapshotable<Category> {
    private final UUID id;
    private String name;
    private boolean active = true;

    public Category(String name) {
        this.id = UUID.randomUUID();
        this.name = ValidationUtils.required(name, "category name");
    }

    private Category(Category source) {
        this.id = source.id;
        this.name = source.name;
        this.active = source.active;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public boolean isActive() {
        return active;
    }

    public void deactivate() {
        this.active = false;
    }

    @Override
    public Category snapshot() {
        return new Category(this);
    }
}
