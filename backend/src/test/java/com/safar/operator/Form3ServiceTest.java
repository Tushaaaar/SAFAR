package com.safar.operator;

import com.safar.marketplace.OperatorOrg;
import com.safar.marketplace.OperatorOrgRepository;
import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class Form3ServiceTest {

    private static final UUID HOTEL_USER_ID = UUID.fromString("11111111-1111-1111-1111-111111111103");
    private static final UUID FOREIGN_TOURIST_ID = UUID.fromString("22222222-2222-2222-2222-222222222201");
    private static final UUID DOMESTIC_TOURIST_ID = UUID.fromString("22222222-2222-2222-2222-222222222202");

    private TouristLookupService touristLookupService;
    private VerificationLogRepository verificationLogRepository;
    private OperatorOrgRepository operatorOrgRepository;
    private Form3Service form3Service;

    @BeforeEach
    void setUp() {
        touristLookupService = mock(TouristLookupService.class);
        verificationLogRepository = mock(VerificationLogRepository.class);
        operatorOrgRepository = mock(OperatorOrgRepository.class);
        form3Service = new Form3Service(touristLookupService, verificationLogRepository, operatorOrgRepository);

        OperatorOrg hotelOrg = new OperatorOrg(
                UUID.fromString("33333333-3333-3333-3333-333333333301"),
                HOTEL_USER_ID,
                "Pinewood Heritage Homestay",
                "HOTEL",
                "Shillong",
                "17AABCP1234H1Z5",
                "acc_test_hotel_01"
        );
        when(operatorOrgRepository.findByOwnerUserId(HOTEL_USER_ID)).thenReturn(Optional.of(hotelOrg));
    }

    @Test
    void generatesStatutoryForm3ForForeignTouristWithin24hWithZeroRawPassport() {
        TouristInternalView foreign = new TouristInternalView(
                FOREIGN_TOURIST_ID, "SAFAR-2026-0001", "Emily Watson", "GB", true, "PASSPORT",
                "48cb23fad261f5edce8a68b01d0baae51eeb8ca2c96893b6a30cfd9415617878", null,
                "+44-7700-900123", "+44-7700-900999", true, "ACTIVE",
                Instant.parse("2027-12-31T23:59:59Z"), "8c53", "ANCHORED", "0x1"
        );
        when(touristLookupService.findByCode("SAFAR-2026-0001")).thenReturn(Optional.of(foreign));

        VerificationLog checkIn = new VerificationLog(
                UUID.randomUUID(), FOREIGN_TOURIST_ID, "SAFAR-2026-0001", HOTEL_USER_ID,
                "HOTEL_CHECKIN", "QR_SIGNED", true, null, false
        );
        when(verificationLogRepository.findTopByTouristIdAndOperatorUserIdAndActionTypeAndResultValidTrueOrderByVerifiedAtDesc(
                FOREIGN_TOURIST_ID, HOTEL_USER_ID, "HOTEL_CHECKIN"
        )).thenReturn(Optional.of(checkIn));

        Form3Response res = form3Service.generateForm3("SAFAR-2026-0001", HOTEL_USER_ID);
        assertThat(res.touristCode()).isEqualTo("SAFAR-2026-0001");
        assertThat(res.nationality()).isEqualTo("GB");
        assertThat(res.withinStatutoryWindow()).isTrue();
        assertThat(res.reportDeadline()).isEqualTo(res.checkedInAt().plus(Duration.ofHours(24)));

        JsonNode json = JsonMapper.builder().build().readTree(JsonMapper.builder().build().writeValueAsString(res));
        assertThat(json.has("docNumber")).isFalse();
        assertThat(json.has("passportNumber")).isFalse();
        assertThat(json.has("phone")).isFalse();
    }

    @Test
    void rejectsDomesticTouristWith400BadRequest() {
        TouristInternalView domestic = new TouristInternalView(
                DOMESTIC_TOURIST_ID, "SAFAR-2026-0002", "Aarav Sharma", "IN", false, "AADHAAR",
                "99aa", null, "+91-9876543210", null, true, "ACTIVE",
                Instant.parse("2027-12-31T23:59:59Z"), "11bb", "ANCHORED", "0x2"
        );
        when(touristLookupService.findByCode("SAFAR-2026-0002")).thenReturn(Optional.of(domestic));

        assertThatThrownBy(() -> form3Service.generateForm3("SAFAR-2026-0002", HOTEL_USER_ID))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("foreign");
    }
}
