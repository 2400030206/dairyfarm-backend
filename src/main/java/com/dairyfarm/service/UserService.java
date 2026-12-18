package com.dairyfarm.service;

import com.dairyfarm.dto.request.*;
import com.dairyfarm.dto.response.*;

public interface UserService {
    UserResponse getUserProfile();

    UserResponse updateUserProfile(ProfileRequest request);

    void changePassword(ChangePasswordRequest request);

    String createRecoveryKey(RecoveryKeyRequest request);

    void resetPassword(ResetPasswordRequest request);
}
