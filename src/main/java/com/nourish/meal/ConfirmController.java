package com.nourish.meal;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ConfirmController {

    private final ConfirmService confirmService;

    public ConfirmController(ConfirmService confirmService) {
        this.confirmService = confirmService;
    }

    // @Valid asks Spring to run the checks in ConfirmRequest before this method is called.
    @PostMapping("/api/meals/{mealId}/confirm")
    public ConfirmResponse confirm(@PathVariable int mealId, @Valid @RequestBody ConfirmRequest request) {
        return confirmService.confirm(mealId, request);
    }
}
