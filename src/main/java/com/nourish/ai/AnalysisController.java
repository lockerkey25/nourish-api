package com.nourish.ai;

import com.nourish.image.ImageNormalizer;
import com.nourish.image.InvalidImageException;
import com.nourish.meal.Meal;
import com.nourish.meal.MealRepository;
import com.nourish.resident.Resident;
import com.nourish.resident.ResidentRepository;
import com.nourish.web.ApiException;
import com.nourish.web.RateLimited;
import java.io.IOException;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * The two routes that take tray photos. The AI only describes what it sees; the rules decide
 * what is flagged, and staff confirm every estimate before it counts.
 */
@RestController
public class AnalysisController {

    private final MealRepository meals;
    private final ResidentRepository residents;
    private final AnalysisRepository analyses;
    private final ImageNormalizer images;
    private final Vision vision;

    public AnalysisController(MealRepository meals, ResidentRepository residents, AnalysisRepository analyses,
            ImageNormalizer images, Vision vision) {
        this.meals = meals;
        this.residents = residents;
        this.analyses = analyses;
        this.images = images;
        this.vision = vision;
    }

    /** Looks at the BEFORE photo only: checks the diet rules and what is visible on the tray. */
    @RateLimited
    @PostMapping("/api/meals/{mealId}/check-before")
    public BeforeCheckResponse checkBefore(@PathVariable int mealId, @RequestPart("before") MultipartFile before) {
        Meal meal = meals.find(mealId).orElseThrow(() -> ApiException.notFound("meal not found"));
        Resident resident = residents.find(meal.residentId()).orElseThrow();

        byte[] beforeImage = clean(before);
        BeforeCheck result;
        try {
            result = vision.checkBefore(meal.items(), beforeImage);
        } catch (AnalysisUnavailableException e) {
            throw ApiException.unavailable("analysis unavailable (" + e.getMessage() + ")");
        }
        return BeforeCheckBuilder.build(meal, resident, result);
    }

    /** Compares the BEFORE and AFTER photos and returns an estimate for staff to review. */
    @RateLimited
    @PostMapping("/api/meals/{mealId}/analyze")
    public AnalyzeResponse analyze(@PathVariable int mealId, @RequestPart("before") MultipartFile before,
            @RequestPart("after") MultipartFile after) {
        Meal meal = meals.find(mealId).orElseThrow(() -> ApiException.notFound("meal not found"));
        Resident resident = residents.find(meal.residentId()).orElseThrow();

        byte[] beforeImage = clean(before);
        byte[] afterImage = clean(after);
        AnalysisResult result;
        try {
            result = vision.analyzeTray(mealId, meal.items(), beforeImage, afterImage);
        } catch (AnalysisUnavailableException e) {
            throw ApiException.unavailable("analysis unavailable, log intake manually (" + e.getMessage() + ")");
        }
        // Save what the AI said exactly as it came, for audit, before anything is checked or changed.
        int analysisId = analyses.save(mealId, result.model(), result.source(), result.analysis());
        return AnalysisBuilder.build(analysisId, meal, resident, result.analysis(), result.source(), result.model());
    }

    // Turns an upload into a cleaned JPEG, or a 400 with Python's message.
    private byte[] clean(MultipartFile upload) {
        try {
            return images.normalize(upload.getBytes());
        } catch (InvalidImageException e) {
            throw ApiException.badRequest("invalid image: " + e.getMessage());
        } catch (IOException e) {
            throw ApiException.badRequest("invalid image: not a readable image");
        }
    }
}
