package com.dairyfarm.dto.response;

import com.dairyfarm.enums.*;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponse {
    private String message;

    private String token;

    private Long userId;

    private Role role;
}
