package com.nourish.weight;

import com.nourish.resident.ResidentRepository;
import com.nourish.web.ApiException;
import com.nourish.web.OkResponse;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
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

    /**
     * Logs a weight. Body: {"weight_kg": 71.5, "log_date": "2026-12-11"} (log_date is optional).
     * A second log for the same day replaces the first.
     *
     * The body is a Map because Python accepted any JSON object here and checked it by hand.
     */
    @PostMapping("/api/residents/{residentId}/weight")
    public OkResponse log(@PathVariable int residentId, @RequestBody Map<String, Object> body) {
        // The range is checked before the resident is looked up, as in Python.
        double weightKg = validWeight(body.get("weight_kg"));
        LocalDate day = dateOrToday(body.get("log_date"));
        residents.find(residentId).orElseThrow(() -> ApiException.notFound("resident not found"));
        weights.save(residentId, day, weightKg);
        return OkResponse.TRUE;
    }

    private static double validWeight(Object value) {
        Double kg = null;
        if (value instanceof Number n) {
            kg = n.doubleValue();
        } else if (value instanceof String text) {
            try {
                kg = Double.parseDouble(text.trim());
            } catch (NumberFormatException e) {
                // falls through to the error below
            }
        }
        if (kg == null || kg < 30 || kg > 200) {
            throw ApiException.unprocessable("weight_kg must be between 30 and 200");
        }
        return kg;
    }

    private LocalDate dateOrToday(Object value) {
        if (value == null || value.toString().isBlank()) {
            return LocalDate.now(clock);
        }
        try {
            return LocalDate.parse(value.toString());
        } catch (DateTimeParseException e) {
            throw ApiException.unprocessable("log_date must be a date like 2026-12-11");
        }
    }
}
