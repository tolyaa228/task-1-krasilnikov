package com.example.demo.dto;

import com.example.demo.model.Batch;

import java.time.Instant;

public record BatchResponse(
        Long id,
        String productName,
        int quantity,
        Instant receivedAt,
        Instant expireAt,
        int status
) {
    public static BatchResponse from(Batch batch) {
        return new BatchResponse(
                batch.getId(),
                batch.getProductName(),
                batch.getQuantity(),
                batch.getReceivedAt(),
                batch.getExpireAt(),
                batch.getStatus().value()
        );
    }
}
