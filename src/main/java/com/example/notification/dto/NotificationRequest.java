package com.example.notification.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.util.Map;

public record NotificationRequest(
        @NotBlank(message = "targetUrl is required")
        String targetUrl,
        @NotBlank(message = "httpMethod is required")
        @Pattern(regexp = "GET|POST|PUT|PATCH|DELETE", message = "HTTP method not supported")
        String httpMethod,
        Map<String, String> headers,
        String body,
        @Min(value = 1, message = "maxAttempts must be positive")
        Integer maxAttempts
) {
}
