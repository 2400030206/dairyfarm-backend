package com.dairyfarm.serviceimpl;

import com.dairyfarm.dto.response.*;
import com.dairyfarm.entity.*;
import com.dairyfarm.entity.User;
import com.dairyfarm.enums.*;
import com.dairyfarm.exception.ResourceNotFoundException;
import com.dairyfarm.repository.*;
import com.dairyfarm.security.CurrentUser;
import com.dairyfarm.service.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
@Transactional
public class NotificationServiceImpl implements NotificationService {
    @Autowired private NotificationRepository notifications;

    @Autowired private UserRepository users;

    @Autowired private CurrentUser current;

    @Autowired private Clock clock;

    @Override
    public void send(User user, String message) {
        notifications.save(new Notification(null, user, message, clock.instant(), false));
    }

    @Override
    public void alertAdmins(String message) {
        for (User admin : users.findByRole(Role.ROLE_ADMIN)) send(admin, message);
    }

    @Override
    public Page<NotificationResponse> inbox(int page, int size) {
        return notifications
                .findByUserUserId(current.id(), Pages.of(page, size, "notificationId"))
                .map(this::response);
    }

    @Override
    public NotificationResponse markRead(Long id) {
        Notification n =
                notifications
                        .findById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Notification"));
        current.checkOwner(n.getUser());
        n.setReadFlag(true);
        return response(n);
    }

    private NotificationResponse response(Notification n) {
        return new NotificationResponse(
                n.getNotificationId(), n.getMessage(), n.getCreatedAt(), n.isReadFlag());
    }
}
