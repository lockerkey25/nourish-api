package com.nourish.history;

import com.nourish.resident.ResidentRepository;
import com.nourish.web.ApiException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class IntakeHistoryController {

    private final ResidentRepository residents;
    private final IntakeHistoryService history;

    public IntakeHistoryController(ResidentRepository residents, IntakeHistoryService history) {
        this.residents = residents;
        this.history = history;
    }

    /** ?days=30 by default. The service keeps it between 1 and 90. */
    @GetMapping("/api/residents/{residentId}/intake-history")
    public IntakeHistory get(@PathVariable int residentId, @RequestParam(defaultValue = "30") int days) {
        var resident = residents.find(residentId).orElseThrow(() -> ApiException.notFound("resident not found"));
        return history.history(resident, days);
    }
}
