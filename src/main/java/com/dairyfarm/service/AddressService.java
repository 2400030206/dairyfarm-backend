package com.dairyfarm.service;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;

import java.util.List;

public interface AddressService {
    AddressResponse addAddress(AddressRequest request);

    AddressResponse updateAddress(Long id, AddressRequest request);

    String snapshot(Long id);

    void deleteAddress(Long id);

    List<AddressResponse> getAddresses();

    AddressResponse setDefaultAddress(Long id);
}
