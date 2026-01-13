package com.example.notification.dto;

import com.example.notification.model.DeliveryStatus;

import java.util.UUID;

public record NotificationResponse(
        UUID id,
        DeliveryStatus status
) {
}
