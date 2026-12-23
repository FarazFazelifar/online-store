package shop.service.impl;

import java.util.UUID;
import shop.model.Address;
import shop.model.Contact;
import shop.model.Customer;
import shop.repository.CustomerRepository;
import shop.service.AuthService;
import shop.service.CustomerProfileService;

public final class DefaultCustomerProfileService implements CustomerProfileService {
    private final AuthService authService;
    private final CustomerRepository customerRepository;

    public DefaultCustomerProfileService(
        AuthService authService, CustomerRepository customerRepository
    ) {
        this.authService = authService;
        this.customerRepository = customerRepository;
    }

    @Override
    public Customer viewProfile(UUID session) {
        return authService.requireAuthenticatedCustomer(session).snapshot();
    }

    @Override
    public Customer updateProfile(UUID session, String name, String email, String mobile) {
        Customer customer = authService.requireAuthenticatedCustomer(session);
        Contact updated = new Contact(email, mobile);
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("name is required");
        }
        for (String key : updated.lookupKeys()) {
            UUID owner = customerRepository.findIdByContactKey(key).orElse(null);
            if (owner != null && !owner.equals(customer.getId())) {
                throw new IllegalArgumentException("contact already registered");
            }
        }
        for (String oldKey : customer.getContact().lookupKeys()) {
            customerRepository.removeContactKey(oldKey);
        }
        customer.updateProfile(name, updated);
        for (String newKey : updated.lookupKeys()) {
            customerRepository.indexContactKey(newKey, customer.getId());
        }
        customerRepository.save(customer);
        return customer.snapshot();
    }

    @Override
    public Address addAddress(UUID session, Address address) {
        Customer customer = authService.requireAuthenticatedCustomer(session);
        customer.addAddress(address);
        customerRepository.save(customer);
        return address;
    }

    @Override
    public Address updateAddress(UUID session, Address oldAddress, Address updated) {
        Customer customer = authService.requireAuthenticatedCustomer(session);
        customer.updateAddress(oldAddress, updated);
        customerRepository.save(customer);
        return updated;
    }

    @Override
    public void deleteAddress(UUID session, Address address) {
        Customer customer = authService.requireAuthenticatedCustomer(session);
        customer.deleteAddress(address);
        customerRepository.save(customer);
    }

    @Override
    public void selectDefaultAddress(UUID session, Address address) {
        Customer customer = authService.requireAuthenticatedCustomer(session);
        customer.selectDefaultAddress(address);
        customerRepository.save(customer);
    }
}
