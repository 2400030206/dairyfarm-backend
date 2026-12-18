package com.dairyfarm.service;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;

public interface UserService {
    UserResponse getUserProfile();

    UserResponse updateUserProfile(ProfileRequest request);

    void changePassword(ChangePasswordRequest request);

    void requestPasswordReset(String email);

    String verifyResetLink(String token);

    void resetPassword(ResetPasswordRequest request);
}
