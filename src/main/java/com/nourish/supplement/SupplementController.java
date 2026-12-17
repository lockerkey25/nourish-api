package com.nourish.supplement;

import com.nourish.resident.ResidentRepository;
import com.nourish.web.ApiException;
import com.nourish.web.OkResponse;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SupplementController {

    private final SupplementRepository supplements;
    private final ResidentRepository residents;
    private final Clock clock;

    public SupplementController(SupplementRepository supplements, ResidentRepository residents, Clock clock) {
        this.supplements = supplements;
        this.residents = residents;
        this.clock = clock;
    }

    @GetMapping("/api/supplements")
    public List<Supplement> catalogue() {
        return supplements.findAll();
    }

    @GetMapping("/api/residents/{residentId}/supplements")
    public List<SupplementLog> forResident(@PathVariable int residentId,
            @RequestParam(name = "log_date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate logDate) {
        residents.find(residentId).orElseThrow(() -> ApiException.notFound("resident not found"));
        return supplements.logsFor(residentId, logDate != null ? logDate : LocalDate.now(clock));
    }

    /** Body: {"1": 2, "3": 1} means 2 tablets of supplement 1 and 1 tablet of supplement 3. */
    @PostMapping("/api/residents/{residentId}/supplements")
    public OkResponse log(@PathVariable int residentId, @RequestBody Map<String, Object> body,
            @RequestParam(name = "log_date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate logDate) {
        residents.find(residentId).orElseThrow(() -> ApiException.notFound("resident not found"));

        Map<Integer, Integer> tablets = new LinkedHashMap<>();
        body.forEach((supplementId, count) -> tablets.put(wholeNumber(supplementId), wholeNumber(count)));
        supplements.saveTablets(residentId, logDate != null ? logDate : LocalDate.now(clock), tablets);
        return OkResponse.TRUE;
    }

    // Python used int(...) on both the key and the value. Anything that is not a whole number is a 422.
    private static int wholeNumber(Object value) {
        try {
            if (value instanceof Number n) {
                return n.intValue();
            }
            return Integer.parseInt(value.toString().trim());
        } catch (NumberFormatException | NullPointerException e) {
            throw ApiException.unprocessable("supplement ids and tablet counts must be whole numbers");
        }
    }
}
