package com.nourish.weight;

import com.nourish.resident.ResidentRepository;
import com.nourish.web.ApiException;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class WeightController {

    /** weightKg is Double (capital D) so it can be null when nothing was logged that day. */
    public record WeightResponse(Double weightKg, LocalDate logDate) {}

    private final WeightRepository weights;
    private final ResidentRepository residents;
    private final Clock clock;

    public WeightController(WeightRepository weights, ResidentRepository residents, Clock clock) {
        this.weights = weights;
        this.residents = residents;
        this.clock = clock;
    }

    @GetMapping("/api/residents/{residentId}/weight")
    public WeightResponse get(@PathVariable int residentId,
            @RequestParam(name = "log_date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate logDate) {
        residents.find(residentId).orElseThrow(() -> ApiException.notFound("resident not found"));
        LocalDate day = logDate != null ? logDate : LocalDate.now(clock);
        return new WeightResponse(weights.find(residentId, day).orElse(null), day);
    }
}
