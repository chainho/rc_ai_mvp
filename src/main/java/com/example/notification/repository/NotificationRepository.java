package com.example.notification.repository;

import com.example.notification.model.DeliveryStatus;
import com.example.notification.model.NotificationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<NotificationEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select n from NotificationEntity n
            where n.status in (:statuses)
              and n.nextAttemptAt <= :deadline
            order by n.createdAt
            """)
    List<NotificationEntity> findDueNotifications(List<DeliveryStatus> statuses, Instant deadline);
}
