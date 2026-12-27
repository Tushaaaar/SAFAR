package com.safar.touristid;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TouristLookupServiceTest {

    @Test
    void evaluatesSeededSafeAndDistressPinsAndMapsInternalView() {
        TouristProfileRepository repo = mock(TouristProfileRepository.class);
        DefaultTouristLookupService service = new DefaultTouristLookupService(repo, new BCryptPasswordEncoder());

        UUID touristId = UUID.fromString("22222222-2222-2222-2222-222222222201");
        TouristProfile seed = new TouristProfile(
                touristId,
                UUID.fromString("11111111-1111-1111-1111-111111111105"),
                "SAFAR-2026-0001",
                "Emily Watson",
                "GB",
                true,
                "PASSPORT",
                "AQIDBAUGBwgJCgsMndXXui2qvuVPA92CWy9RhIiG1dEePC0UJCuHzD8=",
                "48cb23fad261f5edce8a68b01d0baae51eeb8ca2c96893b6a30cfd9415617878",
                null,
                "+44-7700-900123",
                "+44-7700-900999",
                "$2a$10$z3ChtWUT49qQUYaPuxQqnuUAn4MbczEXKaOQQLUt/jBnPJ3tAcgKO",
                "$2a$10$6BKYvDDoSczLYRe.kVIRCe8b4bF9kBFUX7MIfxg4sGgGKTglPkIlO",
                true,
                Instant.parse("2026-12-27T00:00:00Z"),
                "ACTIVE",
                Instant.parse("2027-12-31T23:59:59Z"),
                "8c538b3c114480d9bebc6849211a2a4e5b82dc00045e3dd195828bb9f91d3169",
                "ANCHORED",
                "0xseed000000000000000000000000000000000000000000000000000000000001"
        );
        when(repo.findByTouristCode("SAFAR-2026-0001")).thenReturn(Optional.of(seed));
        when(repo.findById(touristId)).thenReturn(Optional.of(seed));

        Optional<TouristInternalView> found = service.findByCode("SAFAR-2026-0001");
        assertThat(found).isPresent();
        assertThat(found.get().fullName()).isEqualTo("Emily Watson");
        assertThat(found.get().isForeign()).isTrue();
        assertThat(found.get().recordHash()).isEqualTo("8c538b3c114480d9bebc6849211a2a4e5b82dc00045e3dd195828bb9f91d3169");

        assertThat(service.evaluatePin(touristId, "1234")).isEqualTo(PinResult.SAFE);
        assertThat(service.evaluatePin(touristId, "9999")).isEqualTo(PinResult.DISTRESS);
        assertThat(service.evaluatePin(touristId, "0000")).isEqualTo(PinResult.INVALID);
    }
}
