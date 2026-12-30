package com.safar.touristid;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class TouristSelfService {

    private final TouristProfileRepository touristProfileRepository;
    private final QrTokenSigner qrTokenSigner;
    private final PasswordEncoder passwordEncoder;

    public TouristSelfService(TouristProfileRepository touristProfileRepository,
                              QrTokenSigner qrTokenSigner,
                              PasswordEncoder passwordEncoder) {
        this.touristProfileRepository = touristProfileRepository;
        this.qrTokenSigner = qrTokenSigner;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public TouristSelfProfileResponse getSelfProfile(UUID userId) {
        return toResponse(findProfileOrThrow(userId));
    }

    @Transactional
    public TouristSelfProfileResponse updateConsent(UUID userId, UpdateConsentRequest request) {
        TouristProfile profile = findProfileOrThrow(userId);
        boolean enabled = Boolean.TRUE.equals(request.trackingConsent());
        profile.setTrackingConsent(enabled);
        if (enabled) {
            profile.setConsentAt(Instant.now());
        }
        touristProfileRepository.save(profile);
        return toResponse(profile);
    }

    @Transactional
    public Map<String, Object> updatePins(UUID userId, UpdatePinsRequest request) {
        TouristProfile profile = findProfileOrThrow(userId);
        if (!passwordEncoder.matches(request.currentSafePin().trim(), profile.getSafePinHash())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Current Safe PIN is incorrect");
        }
        String newSafe = request.newSafePin().trim();
        String newDistress = request.newDistressPin().trim();
        if (newSafe.equals(newDistress)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Safe PIN and Silent-Distress PIN must be distinct");
        }
        profile.setSafePinHash(passwordEncoder.encode(newSafe));
        profile.setDistressPinHash(passwordEncoder.encode(newDistress));
        touristProfileRepository.save(profile);
        return Map.of("updated", true, "touristCode", profile.getTouristCode());
    }

    private TouristProfile findProfileOrThrow(UUID userId) {
        return touristProfileRepository.findByUserId(userId)
                .or(() -> touristProfileRepository.findById(userId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Digital Tourist ID profile not found"));
    }

    private TouristSelfProfileResponse toResponse(TouristProfile p) {
        String qrToken = "ACTIVE".equalsIgnoreCase(p.getStatus())
                ? qrTokenSigner.sign(p.getTouristCode(), p.getExpiresAt().getEpochSecond())
                : null;
        return new TouristSelfProfileResponse(
                p.getId(),
                p.getTouristCode(),
                p.getFullName(),
                p.getNationality() != null ? p.getNationality().trim() : null,
                p.isForeign(),
                p.getDocType(),
                p.getPhotoUrl(),
                p.getPhone(),
                p.getEmergencyContact(),
                p.isTrackingConsent(),
                p.getConsentAt(),
                p.getStatus(),
                p.getExpiresAt(),
                qrToken,
                p.getRecordHash() != null ? p.getRecordHash().trim() : null,
                p.getChainSyncStatus(),
                p.getBlockchainTxHash()
        );
    }
}
