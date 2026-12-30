package com.safar.operator;

import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class VerifyService {

    private static final Set<String> ALLOWED_ACTIONS = Set.of(
            "HOTEL_CHECKIN", "CAB_BOARDING", "BIKE_RENTAL", "GENERAL_VERIFY"
    );

    private final TouristLookupService touristLookupService;
    private final VerificationLogRepository verificationLogRepository;
    private final byte[] qrHmacSecretBytes;
    private final OperatorEscrowCoordinator escrowCoordinator;

    public VerifyService(
            TouristLookupService touristLookupService,
            VerificationLogRepository verificationLogRepository,
            String qrHmacSecret
    ) {
        this(touristLookupService, verificationLogRepository, qrHmacSecret, (OperatorEscrowCoordinator) null);
    }

    public VerifyService(
            TouristLookupService touristLookupService,
            VerificationLogRepository verificationLogRepository,
            String qrHmacSecret,
            OperatorEscrowCoordinator escrowCoordinator
    ) {
        this.touristLookupService = touristLookupService;
        this.verificationLogRepository = verificationLogRepository;
        this.qrHmacSecretBytes = qrHmacSecret.getBytes(StandardCharsets.UTF_8);
        this.escrowCoordinator = escrowCoordinator;
    }

    @org.springframework.beans.factory.annotation.Autowired
    public VerifyService(
            TouristLookupService touristLookupService,
            VerificationLogRepository verificationLogRepository,
            @Value("${safar.crypto.qr-hmac-secret:safar-dev-only-qr-hmac-secret-key}") String qrHmacSecret,
            Optional<OperatorEscrowCoordinator> escrowCoordinator
    ) {
        this(touristLookupService, verificationLogRepository, qrHmacSecret, escrowCoordinator.orElse(null));
    }

    @Transactional
    public VerifyTouristResponse verify(VerifyTouristRequest request, UUID operatorId) {
        String raw = request.qrOrCode().trim();
        String actionType = normalizeAction(request.actionType());

        boolean isSignedQr = raw.contains(".");
        String method = isSignedQr ? "QR_SIGNED" : "MANUAL_CODE";
        String touristCode;

        if (isSignedQr) {
            String[] parts = raw.split("\\.", -1);
            if (parts.length != 3 || parts[0].isBlank() || parts[1].isBlank() || parts[2].isBlank()) {
                return recordAndRespond(null, truncateCode(raw), operatorId, actionType, method, false, "MALFORMED_QR", null);
            }
            touristCode = parts[0];
            long qrEpoch;
            try {
                qrEpoch = Long.parseLong(parts[1]);
            } catch (NumberFormatException ex) {
                return recordAndRespond(null, truncateCode(touristCode), operatorId, actionType, method, false, "MALFORMED_QR", null);
            }
            if (!verifyQrSignature(touristCode + "." + qrEpoch, parts[2])) {
                return recordAndRespond(null, truncateCode(touristCode), operatorId, actionType, method, false, "INVALID_SIGNATURE", null);
            }
            if (Instant.ofEpochSecond(qrEpoch).isBefore(Instant.now())) {
                return recordAndRespond(null, truncateCode(touristCode), operatorId, actionType, method, false, "QR_EXPIRED", null);
            }
        } else {
            touristCode = raw;
        }

        Optional<TouristInternalView> touristOpt = touristLookupService.findByCode(touristCode);
        if (touristOpt.isEmpty()) {
            return recordAndRespond(null, truncateCode(touristCode), operatorId, actionType, method, false, "NOT_FOUND", null);
        }

        TouristInternalView tourist = touristOpt.get();
        Instant now = Instant.now();
        if (!"ACTIVE".equalsIgnoreCase(tourist.status())) {
            return recordAndRespond(tourist, truncateCode(tourist.touristCode()), operatorId, actionType, method, false, "ID_" + tourist.status().toUpperCase(), tourist.status());
        }
        if (tourist.expiresAt() != null && !tourist.expiresAt().isAfter(now)) {
            return recordAndRespond(tourist, truncateCode(tourist.touristCode()), operatorId, actionType, method, false, "ID_EXPIRED", "EXPIRED");
        }

        return recordAndRespond(tourist, truncateCode(tourist.touristCode()), operatorId, actionType, method, true, "OK", tourist.status());
    }

    @Transactional(readOnly = true)
    public List<VerificationLogView> listRecentForOperator(UUID operatorId) {
        return verificationLogRepository.findTop20ByOperatorUserIdOrderByVerifiedAtDesc(operatorId)
                .stream()
                .map(l -> new VerificationLogView(
                        l.getId(),
                        l.getScannedCode(),
                        l.getActionType(),
                        l.getVerificationMethod(),
                        l.isResultValid(),
                        l.getFailureReason(),
                        l.isOtpVerified(),
                        l.getVerifiedAt()
                ))
                .toList();
    }

    private VerifyTouristResponse recordAndRespond(TouristInternalView tourist,
                                                   String scannedCode,
                                                   UUID operatorId,
                                                   String actionType,
                                                   String method,
                                                   boolean valid,
                                                   String reason,
                                                   String statusOverride) {
        VerificationLog log = new VerificationLog(
                UUID.randomUUID(),
                tourist != null ? tourist.id() : null,
                scannedCode,
                operatorId,
                actionType,
                method,
                valid,
                valid ? null : reason,
                false
        );
        verificationLogRepository.save(log);
        if (valid && tourist != null && escrowCoordinator != null) {
            escrowCoordinator.onQrVerified(tourist.id(), operatorId, actionType, log.getId());
        }

        return new VerifyTouristResponse(
                valid,
                reason,
                tourist != null ? tourist.touristCode() : scannedCode,
                valid && tourist != null ? tourist.fullName() : null,
                valid && tourist != null ? resolveSafePhotoUrl(tourist.photoUrl()) : null,
                statusOverride != null ? statusOverride : (tourist != null ? tourist.status() : "INVALID"),
                tourist != null ? tourist.expiresAt() : null,
                method
        );
    }

    private boolean verifyQrSignature(String payload, String providedSig) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(qrHmacSecretBytes, "HmacSHA256"));
            byte[] expected = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            byte[] actual = Base64.getUrlDecoder().decode(providedSig);
            return MessageDigest.isEqual(expected, actual);
        } catch (Exception ex) {
            return false;
        }
    }

    private static String normalizeAction(String actionType) {
        if (actionType == null || actionType.isBlank()) {
            return "GENERAL_VERIFY";
        }
        String upper = actionType.trim().toUpperCase();
        return ALLOWED_ACTIONS.contains(upper) ? upper : "GENERAL_VERIFY";
    }

    private static String truncateCode(String code) {
        if (code == null) return null;
        return code.length() <= 32 ? code : code.substring(0, 32);
    }

    private static String resolveSafePhotoUrl(String rawPhotoUrl) {
        if (rawPhotoUrl == null || rawPhotoUrl.isBlank()) {
            return null;
        }
        if (rawPhotoUrl.startsWith("/api/files/photos/")) {
            return rawPhotoUrl;
        }
        int slash = Math.max(rawPhotoUrl.lastIndexOf('/'), rawPhotoUrl.lastIndexOf('\\'));
        String fileName = slash >= 0 ? rawPhotoUrl.substring(slash + 1) : rawPhotoUrl;
        return "/api/files/photos/" + fileName;
    }
}
