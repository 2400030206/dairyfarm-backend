package com.dairyfarm.dto.response;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AddressResponse {
    private Long addressId;

    private String fullName;

    private String phoneNumber;

    private String houseNumber;

    private String street;

    private String city;

    private String state;

    private String pincode;

    private String landmark;

    private boolean defaultAddress;
}
