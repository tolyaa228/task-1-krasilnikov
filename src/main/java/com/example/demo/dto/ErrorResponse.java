package com.example.demo.dto;

import org.springframework.http.HttpStatus;

import java.time.LocalDateTime;

public record ErrorResponse (
        int status,
        String message,
        LocalDateTime now
) {}
