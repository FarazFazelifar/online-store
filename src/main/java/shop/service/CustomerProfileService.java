package shop.service;

import java.util.UUID;
import shop.model.Address;
import shop.model.Customer;

public interface CustomerProfileService {
    Customer viewProfile(UUID session);
    Customer updateProfile(UUID session, String name, String email, String mobile);
    Address addAddress(UUID session, Address address);
    Address updateAddress(UUID session, Address oldAddress, Address updated);
    void deleteAddress(UUID session, Address address);
    void selectDefaultAddress(UUID session, Address address);
}
