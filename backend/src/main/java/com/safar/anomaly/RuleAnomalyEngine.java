package com.safar.anomaly;

import com.safar.blockchain.BlockchainIdService;
import com.safar.blockchain.ChainVerification;
import com.safar.blockchain.RecordHasher;
import com.safar.incident.IncidentTriggerService;
import com.safar.incident.IncidentType;
import com.safar.touristid.TouristInternalView;
import com.safar.touristid.TouristLookupService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class RuleAnomalyEngine {

    public static final String ENGINE_NAME = "RULE_V1";

    private final TouristLookupService touristLookupService;
    private final IncidentTriggerService incidentTriggerService;
    private final BlockchainIdService blockchainIdService;
    private final AnomalyScoreRepository anomalyScoreRepository;
    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    public RuleAnomalyEngine(TouristLookupService touristLookupService,
                             IncidentTriggerService incidentTriggerService,
                             BlockchainIdService blockchainIdService,
                             AnomalyScoreRepository anomalyScoreRepository) {
        this.touristLookupService = touristLookupService;
        this.incidentTriggerService = incidentTriggerService;
        this.blockchainIdService = blockchainIdService;
        this.anomalyScoreRepository = anomalyScoreRepository;
    }

    @Transactional
    public AnomalyAssessmentDto assessByCode(String touristCode) {
        TouristInternalView t = touristLookupService.findByCode(touristCode.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tourist ID not found: " + touristCode));

        int score = 100;
        Map<String, Object> factors = new LinkedHashMap<>();

        Set<IncidentType> openTypes = incidentTriggerService.findOpenIncidentTypes(t.id());
        List<String> openTypeNames = openTypes.stream().map(Enum::name).sorted().toList();
        factors.put("openIncidents", openTypeNames);

        int incidentPenalty = 0;
        for (IncidentType type : openTypes) {
            incidentPenalty += switch (type) {
                case SOS_POLICE, SOS_AMBULANCE, SILENT_DISTRESS, PIN_LOCKOUT_ALERT -> 45;
                case ROUTE_DEVIATION, RISK_ZONE, SIGNAL_LOSS -> 25;
                case ANOMALY_ALERT -> 15;
            };
        }
        score -= incidentPenalty;
        factors.put("incidentPenalty", incidentPenalty);

        if (!t.trackingConsent()) {
            score -= 10;
            factors.put("trackingConsent", false);
        } else {
            factors.put("trackingConsent", true);
        }

        if (!"ACTIVE".equalsIgnoreCase(t.status())) {
            score -= 30;
            factors.put("idStatusPenalty", 30);
        }

        String liveHash = RecordHasher.compute(
                t.touristCode(), t.fullName(), t.docType(), t.docBlindIndex(), t.expiresAt().getEpochSecond()
        );
        boolean dbHashOk = t.recordHash() != null && liveHash.equalsIgnoreCase(t.recordHash().trim());
        ChainVerification chain = blockchainIdService.verify(t.touristCode(), liveHash);
        boolean chainTampered = !dbHashOk || (chain.anchored() && !chain.onChainMatch());
        factors.put("chainTampered", chainTampered);
        if (chainTampered) {
            score -= 40;
        }

        int clampedScore = Math.max(0, Math.min(100, score));
        String riskBand = clampedScore >= 80 ? "SAFE" : (clampedScore >= 50 ? "ELEVATED" : "CRITICAL");
        Instant now = Instant.now();

        String factorsJson = jsonMapper.writeValueAsString(factors);
        anomalyScoreRepository.save(new AnomalyScore(null, t.id(), clampedScore, ENGINE_NAME, factorsJson, now));

        return new AnomalyAssessmentDto(
                t.id(),
                t.touristCode(),
                clampedScore,
                riskBand,
                ENGINE_NAME,
                factors,
                now
        );
    }
}
