package com.findit.server.domain.notification;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;

public interface NotificationRepository {

    Optional<Notification> findById(String id);

    List<Notification> findByUserId(String userId, Pageable pageable);

    long countByUserIdAndReadFalse(String userId);

    Notification save(Notification notification);

    List<Notification> saveAll(List<Notification> notifications);

    int markAllRead(String userId);
}
