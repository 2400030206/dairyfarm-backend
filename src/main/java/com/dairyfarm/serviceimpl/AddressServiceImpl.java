package com.dairyfarm.serviceimpl;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.exception.ResourceNotFoundException;
import com.dairyfarm.repository.*;
import com.dairyfarm.security.CurrentUser;
import com.dairyfarm.service.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
public class AddressServiceImpl implements AddressService {
    @Autowired private AddressRepository addresses;

    @Autowired private CurrentUser current;

    @Override
    public AddressResponse addAddress(AddressRequest request) {
        Address address = new Address();
        address.setUser(current.lock());
        return save(address, request);
    }

    @Override
    public AddressResponse updateAddress(Long id, AddressRequest request) {
        current.lock();
        return save(owned(id), request);
    }

    private AddressResponse save(Address a, AddressRequest request) {
        a.setFullName(request.getFullName());
        a.setPhoneNumber(request.getPhoneNumber());
        a.setHouseNumber(request.getHouseNumber());
        a.setStreet(request.getStreet());
        a.setCity(request.getCity());
        a.setState(request.getState());
        a.setPincode(request.getPincode());
        a.setLandmark(request.getLandmark());
        if (request.isDefaultAddress()) resetDefaults();
        a.setDefaultAddress(request.isDefaultAddress());
        return response(addresses.save(a));
    }

    private void resetDefaults() {
        for (Address a : addresses.findByUserUserId(current.id())) a.setDefaultAddress(false);
    }

    private Address owned(Long id) {
        return addresses
                .findByAddressIdAndUserUserId(id, current.id())
                .orElseThrow(() -> new ResourceNotFoundException("Address"));
    }

    @Override
    public String snapshot(Long id) {
        return owned(id).snapshot();
    }

    @Override
    public void deleteAddress(Long id) {
        current.lock();
        addresses.delete(owned(id));
    }

    @Override
    public List<AddressResponse> getAddresses() {
        List<AddressResponse> result = new ArrayList<>();
        for (Address a : addresses.findByUserUserId(current.id())) result.add(response(a));
        return result;
    }

    @Override
    public AddressResponse setDefaultAddress(Long id) {
        current.lock();
        Address a = owned(id);
        resetDefaults();
        a.setDefaultAddress(true);
        return response(a);
    }

    private AddressResponse response(Address a) {
        return new AddressResponse(
                a.getAddressId(),
                a.getFullName(),
                a.getPhoneNumber(),
                a.getHouseNumber(),
                a.getStreet(),
                a.getCity(),
                a.getState(),
                a.getPincode(),
                a.getLandmark(),
                a.isDefaultAddress());
    }
}
