package com.safar.anomaly;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/safety/anomaly")
public class AnomalyController {

    private final RuleAnomalyEngine ruleAnomalyEngine;

    public AnomalyController(RuleAnomalyEngine ruleAnomalyEngine) {
        this.ruleAnomalyEngine = ruleAnomalyEngine;
    }

    @GetMapping("/{touristCode}")
    public AnomalyAssessmentDto assessTourist(@PathVariable("touristCode") String touristCode) {
        return ruleAnomalyEngine.assessByCode(touristCode);
    }
}
