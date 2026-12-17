package com.nourish.resident;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Routes about residents. Keep it thin: ask the repository, return the answer. */
@RestController
public class ResidentController {

    private final ResidentRepository residents;

    public ResidentController(ResidentRepository residents) {
        this.residents = residents;
    }

    @GetMapping("/api/residents")
    public List<Resident> list() {
        return residents.findAll();
    }
}
