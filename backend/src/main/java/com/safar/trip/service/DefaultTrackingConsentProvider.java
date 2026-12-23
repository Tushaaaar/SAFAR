package com.safar.trip.service;

import org.springframework.stereotype.Component;

@Component
public class DefaultTrackingConsentProvider implements TrackingConsentProvider {
    @Override
    public boolean isTrackingAllowed() {
        return true;
    }
}
