package com.dairyfarm.dto.response;

import com.dairyfarm.enums.*;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserResponse {
    private Long userId;

    private String fullName;

    private String email;

    private String mobileNumber;

    private Role role;
}
