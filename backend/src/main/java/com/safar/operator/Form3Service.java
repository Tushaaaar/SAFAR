package com.safar.operator;

import com.safar.marketplace.OperatorOrg;
import com.safar.marketplace.OperatorOrgRepository;
import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
public class Form3Service {

    private static final Duration STATUTORY_WINDOW = Duration.ofHours(24);

    private final TouristLookupService touristLookupService;
    private final VerificationLogRepository verificationLogRepository;
    private final OperatorOrgRepository operatorOrgRepository;

    public Form3Service(TouristLookupService touristLookupService,
                        VerificationLogRepository verificationLogRepository,
                        OperatorOrgRepository operatorOrgRepository) {
        this.touristLookupService = touristLookupService;
        this.verificationLogRepository = verificationLogRepository;
        this.operatorOrgRepository = operatorOrgRepository;
    }

    @Transactional(readOnly = true)
    public Form3Response generateForm3(String touristCode, UUID operatorUserId) {
        TouristInternalView tourist = touristLookupService.findByCode(touristCode.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tourist ID not found"));

        if (!tourist.isForeign() || "IN".equalsIgnoreCase(tourist.nationality())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Statutory Form III applies only to foreign nationals");
        }

        VerificationLog checkIn = verificationLogRepository
                .findTopByTouristIdAndOperatorUserIdAndActionTypeAndResultValidTrueOrderByVerifiedAtDesc(
                        tourist.id(), operatorUserId, "HOTEL_CHECKIN"
                )
                .or(() -> verificationLogRepository.findTopByTouristIdAndActionTypeAndResultValidTrueOrderByVerifiedAtDesc(
                        tourist.id(), "HOTEL_CHECKIN"
                ))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Valid HOTEL_CHECKIN QR verification is required before generating Form III"
                ));

        Instant now = Instant.now();
        Instant reportDeadline = checkIn.getVerifiedAt().plus(STATUTORY_WINDOW);
        if (now.isAfter(reportDeadline)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "HOTEL_CHECKIN is older than 24 hours; fresh check-in scan required"
            );
        }

        OperatorOrg org = operatorOrgRepository.findByOwnerUserId(operatorUserId).orElse(null);
        String hotelName = org != null ? org.getOrgName() : "SAFAR Verified Accommodation";
        String hotelCity = org != null ? org.getCity() : "Shillong";
        String hotelGstin = org != null ? org.getGstin() : null;

        String blindIdx = tourist.docBlindIndex();
        String auditRef = (blindIdx != null && blindIdx.length() >= 8)
                ? "SAFAR-IDX-" + blindIdx.substring(blindIdx.length() - 8).toUpperCase()
                : "SAFAR-VERIFIED";

        return new Form3Response(
                tourist.touristCode(),
                tourist.fullName(),
                tourist.nationality(),
                tourist.isForeign(),
                tourist.docType(),
                auditRef,
                hotelName,
                hotelCity,
                hotelGstin,
                checkIn.getVerifiedAt(),
                reportDeadline,
                now.isBefore(reportDeadline)
        );
    }
}
