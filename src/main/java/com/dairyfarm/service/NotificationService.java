package com.dairyfarm.service;

import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.User;

import org.springframework.data.domain.Page;

public interface NotificationService {
    void send(User user, String message);

    void alertAdmins(String message);

    Page<NotificationResponse> inbox(int page, int size);

    NotificationResponse markRead(Long id);
}
