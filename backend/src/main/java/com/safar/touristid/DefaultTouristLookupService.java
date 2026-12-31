package com.safar.touristid;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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
    @Transactional(readOnly = true)
    public Optional<TouristInternalView> findByCode(String touristCode) {
        if (touristCode == null || touristCode.isBlank()) {
            return Optional.empty();
        }
        return touristProfileRepository.findByTouristCode(touristCode.trim()).map(this::toView);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<TouristInternalView> findById(UUID touristId) {
        if (touristId == null) {
            return Optional.empty();
        }
        return touristProfileRepository.findById(touristId)
                .or(() -> touristProfileRepository.findByUserId(touristId))
                .map(this::toView);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<UUID, TouristInternalView> findByIds(Set<UUID> touristIds) {
        if (touristIds == null || touristIds.isEmpty()) {
            return Map.of();
        }
        Map<UUID, TouristInternalView> result = new LinkedHashMap<>();
        for (TouristProfile profile : touristProfileRepository.findAllById(touristIds)) {
            result.put(profile.getId(), toView(profile));
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, Long> countSummaryStats() {
        long total = touristProfileRepository.count();
        long active = touristProfileRepository.countByStatus("ACTIVE");
        long pendingAnchors = touristProfileRepository.countByChainSyncStatus("PENDING");
        return Map.of(
                "totalIssued", total,
                "activePasses", active,
                "pendingChainAnchors", pendingAnchors,
                "revokedOrLostPasses", Math.max(0L, total - active)
        );
    }

    @Override
    @Transactional(readOnly = true)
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
