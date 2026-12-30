package com.safar.operator;

import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class OtpService {

    public static final int MAX_OTP_ATTEMPTS = 3;
    private static final Duration OTP_TTL = Duration.ofMinutes(5);
    private static final int GCM_IV_BYTES = 12;
    private static final int GCM_TAG_BITS = 128;

    private final OtpChallengeRepository otpChallengeRepository;
    private final VerificationLogRepository verificationLogRepository;
    private final TouristLookupService touristLookupService;
    private final PasswordEncoder passwordEncoder;
    private final SecretKeySpec aesKeySpec;
    private final OperatorEscrowCoordinator escrowCoordinator;
    private final SecureRandom secureRandom = new SecureRandom();

    public OtpService(
            OtpChallengeRepository otpChallengeRepository,
            VerificationLogRepository verificationLogRepository,
            TouristLookupService touristLookupService,
            PasswordEncoder passwordEncoder,
            String aesKey
    ) {
        this(otpChallengeRepository, verificationLogRepository, touristLookupService, passwordEncoder, aesKey, (OperatorEscrowCoordinator) null);
    }

    public OtpService(
            OtpChallengeRepository otpChallengeRepository,
            VerificationLogRepository verificationLogRepository,
            TouristLookupService touristLookupService,
            PasswordEncoder passwordEncoder,
            String aesKey,
            OperatorEscrowCoordinator escrowCoordinator
    ) {
        this.otpChallengeRepository = otpChallengeRepository;
        this.verificationLogRepository = verificationLogRepository;
        this.touristLookupService = touristLookupService;
        this.passwordEncoder = passwordEncoder;
        byte[] raw = aesKey.getBytes(StandardCharsets.UTF_8);
        byte[] keyBytes = (raw.length == 16 || raw.length == 24 || raw.length == 32) ? raw : sha256(raw);
        this.aesKeySpec = new SecretKeySpec(keyBytes, "AES");
        this.escrowCoordinator = escrowCoordinator;
    }

    @org.springframework.beans.factory.annotation.Autowired
    public OtpService(
            OtpChallengeRepository otpChallengeRepository,
            VerificationLogRepository verificationLogRepository,
            TouristLookupService touristLookupService,
            PasswordEncoder passwordEncoder,
            @Value("${safar.crypto.aes-key:safar-dev-only-aes256-key-32byte}") String aesKey,
            Optional<OperatorEscrowCoordinator> escrowCoordinator
    ) {
        this(otpChallengeRepository, verificationLogRepository, touristLookupService, passwordEncoder, aesKey, escrowCoordinator.orElse(null));
    }

    @Transactional
    public OtpChallengeResponse requestChallenge(OtpChallengeRequest request, UUID operatorUserId) {
        TouristInternalView tourist = touristLookupService.findByCode(request.touristCode().trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tourist ID not found"));

        if (!"ACTIVE".equalsIgnoreCase(tourist.status())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tourist Digital ID is not ACTIVE");
        }

        String purpose = (request.purpose() != null && !request.purpose().isBlank())
                ? request.purpose().trim().toUpperCase(Locale.ROOT)
                : "BIKE_RENTAL";

        String plainCode = String.format(Locale.ROOT, "%06d", secureRandom.nextInt(1_000_000));
        Instant expiresAt = Instant.now().plus(OTP_TTL);

        OtpChallenge challenge = new OtpChallenge(
                UUID.randomUUID(),
                tourist.id(),
                operatorUserId,
                purpose,
                passwordEncoder.encode(plainCode),
                encryptForTourist(plainCode),
                expiresAt
        );
        otpChallengeRepository.save(challenge);

        return new OtpChallengeResponse(
                challenge.getId(),
                tourist.touristCode(),
                purpose,
                expiresAt,
                MAX_OTP_ATTEMPTS,
                "CHALLENGE_SENT"
        );
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public OtpVerifyResponse verifyChallenge(OtpVerifyRequest request, UUID operatorUserId) {
        OtpChallenge challenge = otpChallengeRepository.findById(request.challengeId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "OTP challenge not found"));

        if (challenge.isConsumed()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "OTP challenge has already been consumed");
        }
        if (challenge.getAttempts() >= MAX_OTP_ATTEMPTS) {
            throw new ResponseStatusException(HttpStatus.LOCKED, "OTP challenge is locked after 3 invalid attempts");
        }
        if (Instant.now().isAfter(challenge.getExpiresAt())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "OTP challenge has expired");
        }

        if (!passwordEncoder.matches(request.otpCode().trim(), challenge.getCodeHash())) {
            challenge.incrementAttempts();
            otpChallengeRepository.save(challenge);
            int remaining = Math.max(0, MAX_OTP_ATTEMPTS - challenge.getAttempts());
            if (remaining == 0) {
                throw new ResponseStatusException(HttpStatus.LOCKED, "OTP challenge is locked after 3 invalid attempts");
            }
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid OTP code (" + remaining + " attempts remaining)");
        }

        challenge.setConsumed(true);
        otpChallengeRepository.save(challenge);

        verificationLogRepository
                .findTopByTouristIdAndOperatorUserIdAndActionTypeAndResultValidTrueOrderByVerifiedAtDesc(
                        challenge.getTouristId(), operatorUserId, challenge.getPurpose()
                )
                .ifPresent(log -> {
                    log.setOtpVerified(true);
                    verificationLogRepository.save(log);
                });

        if (escrowCoordinator != null) {
            escrowCoordinator.onOtpVerified(challenge.getTouristId(), operatorUserId, challenge.getPurpose());
        }

        return new OtpVerifyResponse(
                true,
                "VERIFIED",
                challenge.getId(),
                challenge.getTouristId(),
                Math.max(0, MAX_OTP_ATTEMPTS - challenge.getAttempts())
        );
    }

    @Transactional(readOnly = true)
    public Optional<TouristActiveOtpResponse> getActiveOtpForTourist(UUID userIdOrTouristId, String optionalTouristCode) {
        Optional<TouristInternalView> touristOpt = (optionalTouristCode != null && !optionalTouristCode.isBlank())
                ? touristLookupService.findByCode(optionalTouristCode.trim())
                : touristLookupService.findById(userIdOrTouristId);

        UUID touristId = touristOpt.map(TouristInternalView::id).orElse(userIdOrTouristId);
        if (touristId == null) {
            return Optional.empty();
        }

        return otpChallengeRepository.findTopByTouristIdAndConsumedFalseOrderByCreatedAtDesc(touristId)
                .filter(c -> c.getAttempts() < MAX_OTP_ATTEMPTS && c.getExpiresAt().isAfter(Instant.now()))
                .map(c -> new TouristActiveOtpResponse(
                        c.getId(),
                        c.getPurpose(),
                        decryptForTourist(c.getPlainForTouristEncrypted()),
                        c.getExpiresAt(),
                        c.getAttempts(),
                        MAX_OTP_ATTEMPTS
                ));
    }

    private String encryptForTourist(String plainOtp) {
        try {
            byte[] iv = new byte[GCM_IV_BYTES];
            secureRandom.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, aesKeySpec, new GCMParameterSpec(GCM_TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(plainOtp.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + encrypted.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
            return Base64.getEncoder().encodeToString(combined);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("OTP encryption failed", ex);
        }
    }

    private String decryptForTourist(String payload) {
        try {
            byte[] combined = Base64.getDecoder().decode(payload);
            byte[] iv = Arrays.copyOfRange(combined, 0, GCM_IV_BYTES);
            byte[] cipherBytes = Arrays.copyOfRange(combined, GCM_IV_BYTES, combined.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, aesKeySpec, new GCMParameterSpec(GCM_TAG_BITS, iv));
            return new String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("OTP decryption failed", ex);
        }
    }

    private static byte[] sha256(byte[] input) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(input);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
