package com.nourish.supplement;

import com.nourish.resident.ResidentRepository;
import com.nourish.web.ApiException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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
}
