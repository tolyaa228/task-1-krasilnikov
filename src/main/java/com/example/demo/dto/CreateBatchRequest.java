package com.example.demo.dto;

public record CreateBatchRequest(
        String productName,
        int quantity,
        Long ttlSeconds
) {}
