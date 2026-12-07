package com.eventcraft.service;

public class GenerationRateLimitException extends RuntimeException {
    public GenerationRateLimitException(String message) {
        super(message);
    }
}
