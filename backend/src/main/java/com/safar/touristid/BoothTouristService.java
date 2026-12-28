package com.safar.touristid;

import com.safar.auth.Role;
import com.safar.auth.User;
import com.safar.auth.UserRepository;
import com.safar.auth.UserStatusCache;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class BoothTouristService {

    private static final Set<String> ALLOWED_DOC_TYPES = Set.of("PASSPORT", "AADHAAR", "DRIVING_LICENSE", "VOTER_ID");
    private static final Set<String> ALLOWED_STATUSES = Set.of("ACTIVE", "REVOKED", "LOST", "EXPIRED");

    private final TouristProfileRepository touristProfileRepository;
    private final UserRepository userRepository;
    private final UserStatusCache userStatusCache;
    private final PasswordEncoder passwordEncoder;
    private final CryptoUtil cryptoUtil;
    private final QrTokenSigner qrTokenSigner;
    private final PhotoStorageService photoStorageService;
    private final SecureRandom secureRandom = new SecureRandom();

    public BoothTouristService(TouristProfileRepository touristProfileRepository,
                               UserRepository userRepository,
                               UserStatusCache userStatusCache,
                               PasswordEncoder passwordEncoder,
                               CryptoUtil cryptoUtil,
                               QrTokenSigner qrTokenSigner,
                               PhotoStorageService photoStorageService) {
        this.touristProfileRepository = touristProfileRepository;
        this.userRepository = userRepository;
        this.userStatusCache = userStatusCache;
        this.passwordEncoder = passwordEncoder;
        this.cryptoUtil = cryptoUtil;
        this.qrTokenSigner = qrTokenSigner;
        this.photoStorageService = photoStorageService;
    }

    @Transactional
    public IssueTouristResponse issueTourist(IssueTouristRequest request, MultipartFile photo) {
        String nationality = request.nationality().trim().toUpperCase(Locale.ROOT);
        boolean isForeign = !"IN".equals(nationality);
        String docType = request.docType().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_DOC_TYPES.contains(docType)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported docType: " + docType);
        }

        String safePin = request.safePin() != null ? request.safePin().trim() : "1234";
        String distressPin = request.distressPin() != null ? request.distressPin().trim() : "9999";
        if (safePin.equals(distressPin)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Safe PIN and Silent-Distress PIN must be distinct");
        }

        String blindIndex = cryptoUtil.computeBlindIndex(docType, request.docNumber());
        if (touristProfileRepository.findByDocBlindIndexAndStatus(blindIndex, "ACTIVE").isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "An ACTIVE Digital Tourist ID already exists for this document");
        }

        String touristCode = generateUniqueTouristCode();
        String username = resolveUniqueUsername(request.username(), touristCode);
        String rawPassword = (request.password() != null && !request.password().isBlank())
                ? request.password().trim()
                : "Safar@" + (1000 + secureRandom.nextInt(9000));

        User touristUser = new User(
                UUID.randomUUID(),
                username,
                passwordEncoder.encode(rawPassword),
                Role.TOURIST,
                null,
                true
        );
        userRepository.save(touristUser);

        String photoUrl = (photo != null && !photo.isEmpty()) ? photoStorageService.storePhoto(photo) : null;
        int validDays = request.validDays() != null ? request.validDays() : 14;
        Instant expiresAt = Instant.now().plus(Duration.ofDays(validDays)).truncatedTo(ChronoUnit.SECONDS);
        boolean consent = Boolean.TRUE.equals(request.trackingConsent());

        String encryptedDoc = cryptoUtil.encrypt(request.docNumber().trim());
        String recordHash = CryptoUtil.computeRecordHash(
                touristCode,
                request.fullName().trim(),
                docType,
                blindIndex,
                expiresAt.getEpochSecond()
        );

        TouristProfile profile = new TouristProfile(
                UUID.randomUUID(),
                touristUser.getId(),
                touristCode,
                request.fullName().trim(),
                nationality,
                isForeign,
                docType,
                encryptedDoc,
                blindIndex,
                photoUrl,
                request.phone().trim(),
                request.emergencyContact() != null ? request.emergencyContact().trim() : null,
                passwordEncoder.encode(safePin),
                passwordEncoder.encode(distressPin),
                consent,
                consent ? Instant.now() : null,
                "ACTIVE",
                expiresAt,
                recordHash,
                "PENDING",
                null
        );
        touristProfileRepository.save(profile);

        String qrToken = qrTokenSigner.sign(touristCode, expiresAt.getEpochSecond());
        return new IssueTouristResponse(
                profile.getId(),
                touristUser.getId(),
                username,
                rawPassword,
                touristCode,
                profile.getFullName(),
                nationality,
                isForeign,
                docType,
                photoUrl,
                consent,
                profile.getStatus(),
                expiresAt,
                qrToken,
                recordHash,
                profile.getChainSyncStatus(),
                profile.getBlockchainTxHash()
        );
    }

    @Transactional
    public BoothTouristSummaryResponse attachPhoto(String touristCode, MultipartFile photo) {
        TouristProfile profile = getByCodeOrThrow(touristCode);
        String photoUrl = photoStorageService.storePhoto(photo);
        profile.setPhotoUrl(photoUrl);
        touristProfileRepository.save(profile);
        return toSummary(profile);
    }

    @Transactional(readOnly = true)
    public List<BoothTouristSummaryResponse> listOrSearch(String q) {
        List<TouristProfile> rows = (q == null || q.isBlank())
                ? touristProfileRepository.findTop20ByOrderByCreatedAtDesc()
                : touristProfileRepository.searchForBooth(q.trim());
        return rows.stream().map(this::toSummary).toList();
    }

    @Transactional(readOnly = true)
    public BoothTouristSummaryResponse getSummary(String touristCode) {
        return toSummary(getByCodeOrThrow(touristCode));
    }

    @Transactional
    public BoothTouristSummaryResponse updateStatus(String touristCode, UpdateTouristStatusRequest request) {
        String targetStatus = request.status().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_STATUSES.contains(targetStatus)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid tourist status: " + targetStatus);
        }
        TouristProfile profile = getByCodeOrThrow(touristCode);
        profile.setStatus(targetStatus);
        if ("REVOKED".equals(targetStatus) || "LOST".equals(targetStatus) || "ACTIVE".equals(targetStatus)) {
            profile.setChainSyncStatus("PENDING");
        }
        touristProfileRepository.save(profile);

        // SEC-6 / P3: Evict cached user status immediately so active tourist JWTs cut off on the very next call
        userStatusCache.evict(profile.getUserId());
        return toSummary(profile);
    }

    private TouristProfile getByCodeOrThrow(String touristCode) {
        return touristProfileRepository.findByTouristCode(touristCode.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tourist ID not found: " + touristCode));
    }

    private BoothTouristSummaryResponse toSummary(TouristProfile p) {
        String qrToken = "ACTIVE".equalsIgnoreCase(p.getStatus())
                ? qrTokenSigner.sign(p.getTouristCode(), p.getExpiresAt().getEpochSecond())
                : null;
        return new BoothTouristSummaryResponse(
                p.getId(),
                p.getTouristCode(),
                p.getFullName(),
                p.getNationality() != null ? p.getNationality().trim() : null,
                p.isForeign(),
                p.getDocType(),
                p.getPhotoUrl(),
                p.isTrackingConsent(),
                p.getStatus(),
                p.getExpiresAt(),
                qrToken,
                p.getRecordHash() != null ? p.getRecordHash().trim() : null,
                p.getChainSyncStatus(),
                p.getBlockchainTxHash(),
                p.getCreatedAt()
        );
    }

    private String generateUniqueTouristCode() {
        long base = touristProfileRepository.count() + 1L;
        for (int attempt = 0; attempt < 20; attempt++) {
            long seq = (attempt == 0) ? base : (1000 + secureRandom.nextInt(9000));
            String candidate = String.format(Locale.ROOT, "SAFAR-2026-%04d", seq);
            if (touristProfileRepository.findByTouristCode(candidate).isEmpty()) {
                return candidate;
            }
        }
        return "SAFAR-2026-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
    }

    private String resolveUniqueUsername(String requested, String touristCode) {
        if (requested != null && !requested.isBlank()) {
            String clean = requested.trim().toLowerCase(Locale.ROOT);
            if (userRepository.existsByUsername(clean)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Username already exists: " + clean);
            }
            return clean;
        }
        String fallback = touristCode.toLowerCase(Locale.ROOT).replace("-", "");
        if (!userRepository.existsByUsername(fallback)) {
            return fallback;
        }
        return fallback + secureRandom.nextInt(1000);
    }
}
