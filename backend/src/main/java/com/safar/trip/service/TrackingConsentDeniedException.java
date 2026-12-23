package com.safar.trip.service;

public class TrackingConsentDeniedException extends RuntimeException {
    public TrackingConsentDeniedException(String message) {
        super(message);
    }
}
