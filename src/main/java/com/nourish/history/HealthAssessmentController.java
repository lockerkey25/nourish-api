package com.nourish.history;

import com.nourish.ai.HealthAssessment;
import com.nourish.resident.ResidentRepository;
import com.nourish.web.ApiException;
import com.nourish.web.RateLimited;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthAssessmentController {

    private final ResidentRepository residents;
    private final HealthAssessmentService assessments;

    public HealthAssessmentController(ResidentRepository residents, HealthAssessmentService assessments) {
        this.residents = residents;
        this.assessments = assessments;
    }

    @RateLimited
    @GetMapping("/api/residents/{residentId}/health-assessment")
    public HealthAssessment get(@PathVariable int residentId, @RequestParam(defaultValue = "30") int days) {
        var resident = residents.find(residentId).orElseThrow(() -> ApiException.notFound("resident not found"));
        return assessments.assess(resident, days);
    }
}
