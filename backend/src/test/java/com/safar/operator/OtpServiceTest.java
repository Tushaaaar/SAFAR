package com.safar.operator;

import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class OtpServiceTest {

    private static final UUID TOURIST_ID = UUID.fromString("22222222-2222-2222-2222-222222222201");
    private static final UUID TOURIST_USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111105");
    private static final UUID BIKE_OPERATOR_ID = UUID.fromString("11111111-1111-1111-1111-111111111106");

    private OtpChallengeRepository otpRepo;
    private VerificationLogRepository logRepo;
    private TouristLookupService touristLookupService;
    private OtpService otpService;
    private final Map<UUID, OtpChallenge> store = new ConcurrentHashMap<>();

    @BeforeEach
    void setUp() {
        store.clear();
        otpRepo = mock(OtpChallengeRepository.class);
        logRepo = mock(VerificationLogRepository.class);
        touristLookupService = mock(TouristLookupService.class);
        PasswordEncoder encoder = new BCryptPasswordEncoder();

        TouristInternalView tourist = new TouristInternalView(
                TOURIST_ID, "SAFAR-2026-0001", "Emily Watson", "GB", true, "PASSPORT",
                "48cb23fad261f5edce8a68b01d0baae51eeb8ca2c96893b6a30cfd9415617878", null,
                "+44-7700-900123", "+44-7700-900999", true, "ACTIVE",
                Instant.parse("2027-12-31T23:59:59Z"), "8c53", "ANCHORED", "0x1"
        );
        when(touristLookupService.findByCode("SAFAR-2026-0001")).thenReturn(Optional.of(tourist));
        when(touristLookupService.findById(TOURIST_USER_ID)).thenReturn(Optional.of(tourist));
        when(touristLookupService.findById(TOURIST_ID)).thenReturn(Optional.of(tourist));

        when(otpRepo.save(any(OtpChallenge.class))).thenAnswer(inv -> {
            OtpChallenge c = inv.getArgument(0);
            store.put(c.getId(), c);
            return c;
        });
        when(otpRepo.findById(any(UUID.class))).thenAnswer(inv -> Optional.ofNullable(store.get(inv.getArgument(0))));
        when(otpRepo.findTopByTouristIdAndConsumedFalseOrderByCreatedAtDesc(TOURIST_ID))
                .thenAnswer(inv -> store.values().stream().filter(c -> !c.isConsumed()).findFirst());

        otpService = new OtpService(otpRepo, logRepo, touristLookupService, encoder, "safar-dev-only-aes256-key-32byte");
    }

    @Test
    void issues6DigitOtpDecryptsForTouristAndVerifiesOnce() {
        OtpChallengeResponse created = otpService.requestChallenge(
                new OtpChallengeRequest("SAFAR-2026-0001", "BIKE_RENTAL"),
                BIKE_OPERATOR_ID
        );
        assertThat(created.challengeId()).isNotNull();
        assertThat(created.purpose()).isEqualTo("BIKE_RENTAL");

        Optional<TouristActiveOtpResponse> activeOpt = otpService.getActiveOtpForTourist(TOURIST_USER_ID, null);
        assertThat(activeOpt).isPresent();
        String plainCode = activeOpt.get().otpCode();
        assertThat(plainCode).matches("\\d{6}");

        OtpVerifyResponse verified = otpService.verifyChallenge(
                new OtpVerifyRequest(created.challengeId(), plainCode),
                BIKE_OPERATOR_ID
        );
        assertThat(verified.verified()).isTrue();
        assertThat(verified.status()).isEqualTo("VERIFIED");

        // Re-using already consumed OTP must fail
        assertThatThrownBy(() -> otpService.verifyChallenge(
                new OtpVerifyRequest(created.challengeId(), plainCode),
                BIKE_OPERATOR_ID
        )).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void locksOtpChallengeAfterThreeInvalidAttempts() {
        OtpChallengeResponse created = otpService.requestChallenge(
                new OtpChallengeRequest("SAFAR-2026-0001", "BIKE_RENTAL"),
                BIKE_OPERATOR_ID
        );
        String realCode = otpService.getActiveOtpForTourist(TOURIST_USER_ID, null).orElseThrow().otpCode();
        String wrongCode = realCode.equals("000000") ? "111111" : "000000";

        for (int i = 0; i < 3; i++) {
            assertThatThrownBy(() -> otpService.verifyChallenge(
                    new OtpVerifyRequest(created.challengeId(), wrongCode),
                    BIKE_OPERATOR_ID
            )).isInstanceOf(ResponseStatusException.class);
        }

        // 4th attempt even with the REAL OTP must be rejected as locked (P4 / SEC-5)
        assertThatThrownBy(() -> otpService.verifyChallenge(
                new OtpVerifyRequest(created.challengeId(), realCode),
                BIKE_OPERATOR_ID
        )).isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("locked");
    }
}
