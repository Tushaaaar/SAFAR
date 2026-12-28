package com.safar.touristid;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Service
public class DefaultTouristLookupService implements TouristLookupService {

    private final TouristProfileRepository touristProfileRepository;
    private final PasswordEncoder passwordEncoder;

    public DefaultTouristLookupService(TouristProfileRepository touristProfileRepository,
                                       PasswordEncoder passwordEncoder) {
        this.touristProfileRepository = touristProfileRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public Optional<TouristInternalView> findByCode(String touristCode) {
        if (touristCode == null || touristCode.isBlank()) {
            return Optional.empty();
        }
        return touristProfileRepository.findByTouristCode(touristCode.trim()).map(this::toView);
    }

    @Override
    public Optional<TouristInternalView> findById(UUID touristId) {
        if (touristId == null) {
            return Optional.empty();
        }
        return touristProfileRepository.findById(touristId)
                .or(() -> touristProfileRepository.findByUserId(touristId))
                .map(this::toView);
    }

    @Override
    public PinResult evaluatePin(UUID touristId, String rawPin) {
        if (touristId == null || rawPin == null || rawPin.isBlank()) {
            return PinResult.INVALID;
        }
        return touristProfileRepository.findById(touristId)
                .or(() -> touristProfileRepository.findByUserId(touristId))
                .map(profile -> {
                    if (passwordEncoder.matches(rawPin, profile.getSafePinHash())) {
                        return PinResult.SAFE;
                    }
                    if (passwordEncoder.matches(rawPin, profile.getDistressPinHash())) {
                        return PinResult.DISTRESS;
                    }
                    return PinResult.INVALID;
                })
                .orElse(PinResult.INVALID);
    }

    private TouristInternalView toView(TouristProfile p) {
        return new TouristInternalView(
                p.getId(),
                p.getTouristCode(),
                p.getFullName(),
                p.getNationality() != null ? p.getNationality().trim() : null,
                p.isForeign(),
                p.getDocType(),
                p.getDocBlindIndex() != null ? p.getDocBlindIndex().trim() : null,
                p.getPhotoUrl(),
                p.getPhone(),
                p.getEmergencyContact(),
                p.isTrackingConsent(),
                p.getStatus(),
                p.getExpiresAt(),
                p.getRecordHash() != null ? p.getRecordHash().trim() : null,
                p.getChainSyncStatus(),
                p.getBlockchainTxHash()
        );
    }
}
