package com.example.notification.service;

import com.example.notification.config.DeliveryProperties;
import com.example.notification.model.DeliveryStatus;
import com.example.notification.model.NotificationEntity;
import com.example.notification.repository.NotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpMethod;
import org.springframework.http.RequestEntity;
import org.springframework.http.ResponseEntity;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.net.URI;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

@Component
public class NotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatcher.class);

    private final NotificationRepository repository;
    private final RestTemplate restTemplate;
    private final DeliveryProperties properties;

    public NotificationDispatcher(NotificationRepository repository,
                                  RestTemplate restTemplate,
                                  DeliveryProperties properties) {
        this.repository = repository;
        this.restTemplate = restTemplate;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${notification.delivery.poll-interval-ms:3000}")
    public void dispatch() {
        List<NotificationEntity> due = repository.findDueNotifications(
                List.copyOf(EnumSet.of(DeliveryStatus.PENDING, DeliveryStatus.DELIVERING, DeliveryStatus.FAILED)),
                Instant.now());
        due.stream()
                .limit(properties.getWorkerBatchSize())
                .forEach(this::deliverSafely);
    }

    @Transactional
    void deliverSafely(NotificationEntity entity) {
        try {
            deliver(entity);
        } catch (Exception ex) {
            log.error("Unexpected failure while delivering notification {}", entity.getId(), ex);
            handleFailure(entity, ex.getMessage());
        }
    }

    private void deliver(NotificationEntity entity) {
        entity.setStatus(DeliveryStatus.DELIVERING);
        entity.setAttemptCount(entity.getAttemptCount() + 1);
        repository.save(entity);

        try {
            ResponseEntity<String> response = restTemplate.exchange(buildRequest(entity), String.class);
            if (response.getStatusCode().is2xxSuccessful()) {
                entity.setStatus(DeliveryStatus.SUCCEEDED);
                entity.setLastError(null);
            } else {
                handleFailure(entity, "Non-2xx response: " + response.getStatusCode());
                return;
            }
        } catch (RestClientException ex) {
            handleFailure(entity, ex.getMessage());
            return;
        }

        entity.setNextAttemptAt(Instant.now());
        repository.save(entity);
    }

    private RequestEntity<String> buildRequest(NotificationEntity entity) {
        RequestEntity.BodyBuilder builder = RequestEntity
                .method(HttpMethod.valueOf(entity.getHttpMethod()), URI.create(entity.getTargetUrl()));
        Map<String, String> headers = entity.getHeaders();
        if (headers != null) {
            headers.forEach(builder::header);
        }
        return builder.body(entity.getBody());
    }

    private void handleFailure(NotificationEntity entity, String errorMessage) {
        entity.setLastError(errorMessage);
        if (entity.getAttemptCount() >= entity.getMaxAttempts()) {
            entity.setStatus(DeliveryStatus.DEAD_LETTER);
            log.warn("Notification {} moved to dead letter after {} attempts", entity.getId(), entity.getAttemptCount());
        } else {
            entity.setStatus(DeliveryStatus.FAILED);
            entity.setNextAttemptAt(calculateNextAttempt(entity.getAttemptCount()));
        }
        repository.save(entity);
    }

    private Instant calculateNextAttempt(int attemptCount) {
        long base = properties.getInitialBackoffSeconds();
        long max = properties.getMaxBackoffSeconds();
        long backoff = (long) (base * Math.pow(2, Math.max(0, attemptCount - 1)));
        backoff = Math.min(backoff, max);
        return Instant.now().plusSeconds(backoff);
    }
}
