package com.example.notification.service;

import com.example.notification.config.DeliveryProperties;
import com.example.notification.dto.NotificationRequest;
import com.example.notification.dto.NotificationResponse;
import com.example.notification.model.DeliveryStatus;
import com.example.notification.model.NotificationEntity;
import com.example.notification.repository.NotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class NotificationService {

    private final NotificationRepository repository;
    private final DeliveryProperties properties;

    public NotificationService(NotificationRepository repository, DeliveryProperties properties) {
        this.repository = repository;
        this.properties = properties;
    }

    @Transactional
    public NotificationResponse enqueue(NotificationRequest request) {
        NotificationEntity entity = new NotificationEntity();
        entity.setTargetUrl(request.targetUrl());
        entity.setHttpMethod(request.httpMethod());
        entity.setHeaders(request.headers() == null ? Map.of() : request.headers());
        entity.setBody(request.body());
        entity.setStatus(DeliveryStatus.PENDING);
        entity.setMaxAttempts(request.maxAttempts() != null ? request.maxAttempts() : properties.getDefaultMaxAttempts());
        entity.setNextAttemptAt(Instant.now());

        NotificationEntity saved = repository.save(entity);
        return new NotificationResponse(saved.getId(), saved.getStatus());
    }

    public NotificationEntity get(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Notification %s not found".formatted(id)));
    }
}
