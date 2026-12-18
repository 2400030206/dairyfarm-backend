package com.dairyfarm.entity;

import jakarta.persistence.*;

import lombok.*;

@Entity
@Table(name = "addresses", indexes = @Index(columnList = "user_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Address {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long addressId;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    private String fullName;

    private String phoneNumber;

    private String houseNumber;

    private String street;

    private String city;

    private String state;

    private String pincode;

    private String landmark;

    private boolean defaultAddress;

    public String snapshot() {
        String location = houseNumber + ", " + street + ", " + city + ", " + state + " " + pincode;
        if (landmark != null && !landmark.isBlank()) location += " (" + landmark + ")";
        return fullName + ", " + phoneNumber + ", " + location;
    }
}
