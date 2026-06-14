package com.findit.server.domain.notification;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;

public interface NotificationRepository {

    Optional<Notification> findById(String id);

    List<Notification> findByUserId(String userId, Pageable pageable);

    long countByUserIdAndReadFalse(String userId);

    /** 동일 (사용자, 습득물, 키워드) 알림이 이미 있는지(멱등성 보장용). */
    boolean existsByUserIdAndItemIdAndKeyword(String userId, String itemId, String keyword);

    Notification save(Notification notification);

    List<Notification> saveAll(List<Notification> notifications);

    int markAllRead(String userId);
}
