package com.safar.trip.service;

/**
 * Cross-block hook for checking whether the authenticated tourist has tracking consent enabled.
 * Member 1/2's security/user block can provide the production implementation without
 * coupling Block 3 directly to other blocks' repositories.
 */
public interface TrackingConsentProvider {
    boolean isTrackingAllowed();
}
