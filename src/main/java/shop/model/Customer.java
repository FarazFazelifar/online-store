package shop.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class Customer implements Snapshotable<Customer> {
    private final UUID id;
    private String name;
    private Contact contact;
    private final List<Address> addresses = new ArrayList<>();
    private Address defaultAddress;

    public Customer(String name, Contact contact) {
        this.id = UUID.randomUUID();
        this.name = ValidationUtils.required(name, "name");
        this.contact = Objects.requireNonNull(contact, "contact is required");
    }

    private Customer(Customer source) {
        this.id = source.id;
        this.name = source.name;
        this.contact = source.contact;
        this.addresses.addAll(source.addresses);
        this.defaultAddress = source.defaultAddress;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public Contact getContact() {
        return contact;
    }

    public List<Address> getAddresses() {
        return new ArrayList<>(addresses);
    }

    public Address getDefaultAddress() {
        return defaultAddress;
    }

    public void updateProfile(String name, Contact contact) {
        this.name = ValidationUtils.required(name, "name");
        this.contact = Objects.requireNonNull(contact, "contact is required");
    }

    public boolean ownsAddress(Address address) {
        return addresses.contains(address);
    }

    public void addAddress(Address address) {
        addresses.add(Objects.requireNonNull(address, "address is required"));
    }

    public void updateAddress(Address oldAddress, Address updated) {
        if (updated == null) {
            throw new IllegalArgumentException("updated address is required");
        }
        int index = addresses.indexOf(oldAddress);
        if (index < 0) {
            throw new IllegalArgumentException("address not owned by customer");
        }
        addresses.set(index, updated);
        if (Objects.equals(defaultAddress, oldAddress)) {
            defaultAddress = updated;
        }
    }

    public void deleteAddress(Address address) {
        if (!addresses.remove(address)) {
            throw new IllegalArgumentException("address not owned by customer");
        }
        if (Objects.equals(defaultAddress, address)) {
            defaultAddress = null;
        }
    }

    public void selectDefaultAddress(Address address) {
        if (!addresses.contains(address)) {
            throw new IllegalArgumentException("address is not owned by customer");
        }
        defaultAddress = address;
    }

    @Override
    public Customer snapshot() {
        return new Customer(this);
    }
}
