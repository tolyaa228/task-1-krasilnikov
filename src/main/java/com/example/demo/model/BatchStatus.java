package com.example.demo.model;

public enum BatchStatus {
    ACTIVE(0),
    EXPIRED(1),
    SOLD_OUT(2);

    private final int value;

    BatchStatus(int value) {
        this.value = value;
    }

    public int value() {
        return value;
    }
}
