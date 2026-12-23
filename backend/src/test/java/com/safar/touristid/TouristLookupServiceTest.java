package com.safar.touristid;

import com.safar.auth.Role;
import com.safar.auth.User;
import com.safar.auth.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@Transactional
class TouristLookupServiceTest {

    @Autowired
    private TouristLookupService touristLookupService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TouristProfileRepository touristProfileRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private UUID touristProfileId;

    @BeforeEach
    void setUp() {
        User user = userRepository.save(new User(
                UUID.randomUUID(),
                "lookup_test_tourist",
                passwordEncoder.encode("Safar@123"),
                Role.TOURIST,
                null,
                true
        ));

        TouristProfile profile = touristProfileRepository.save(new TouristProfile(
                UUID.randomUUID(),
                user.getId(),
                "SAFAR-2026-9901",
                "Aarav Sharma",
                "IN",
                false,
                "AADHAAR",
                "encrypted-doc-payload",
                "a".repeat(64),
                "/uploads/aarav.jpg",
                "+919876543210",
                "+919876500000",
                passwordEncoder.encode("1234"),
                passwordEncoder.encode("9999"),
                true,
                Instant.now(),
                "ACTIVE",
                Instant.parse("2027-12-31T23:59:59Z"),
                "b".repeat(64),
                "PENDING",
                null
        ));
        this.touristProfileId = profile.getId();
    }

    @Test
    void findByCodeAndIdReturnInternalView() {
        Optional<TouristInternalView> byCode = touristLookupService.findByCode("SAFAR-2026-9901");
        assertThat(byCode).isPresent();
        assertThat(byCode.get().id()).isEqualTo(touristProfileId);
        assertThat(byCode.get().fullName()).isEqualTo("Aarav Sharma");
        assertThat(byCode.get().nationality()).isEqualTo("IN");
        assertThat(byCode.get().status()).isEqualTo("ACTIVE");

        Optional<TouristInternalView> byId = touristLookupService.findById(touristProfileId);
        assertThat(byId).isPresent();
        assertThat(byId.get().touristCode()).isEqualTo("SAFAR-2026-9901");
    }

    @Test
    void evaluatePinDistinguishesSafeDistressAndInvalid() {
        assertThat(touristLookupService.evaluatePin(touristProfileId, "1234")).isEqualTo(PinResult.SAFE);
        assertThat(touristLookupService.evaluatePin(touristProfileId, "9999")).isEqualTo(PinResult.DISTRESS);
        assertThat(touristLookupService.evaluatePin(touristProfileId, "0000")).isEqualTo(PinResult.INVALID);
        assertThat(touristLookupService.evaluatePin(UUID.randomUUID(), "1234")).isEqualTo(PinResult.INVALID);
    }
}
