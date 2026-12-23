package com.safar.touristid;

import java.util.Optional;
import java.util.UUID;

public interface TouristLookupService {
    Optional<TouristInternalView> findByCode(String touristCode);
    Optional<TouristInternalView> findById(UUID touristId);
    PinResult evaluatePin(UUID touristId, String rawPin);
}
