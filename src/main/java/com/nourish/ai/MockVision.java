package com.nourish.ai;

import com.nourish.meal.MenuItem;
import java.util.ArrayList;
import java.util.List;

/**
 * Fake AI answers, the same every time, so the app can be built and tested offline.
 * Ported from _mock() and the mock branches in legacy-python/app/gemini.py.
 *
 * The fake percentages and the "(mock)" texts are part of the contract: the recorded responses
 * contain them, so they must be copied exactly.
 */
public class MockVision implements Vision {

    // Which percent each food gets: pattern[(menu item id + position on the tray) % 6].
    private static final int[] PATTERN = {25, 80, 50, 100, 10, 65};

    @Override
    public AnalysisResult analyzeTray(int mealId, List<MenuItem> servedItems, byte[] before, byte[] after) {
        List<ItemEstimate> estimates = new ArrayList<>();
        for (int i = 0; i < servedItems.size(); i++) {
            MenuItem item = servedItems.get(i);
            estimates.add(new ItemEstimate(
                    item.id(),
                    true,
                    "(mock) full portion of " + item.name(),
                    "(mock) partly eaten",
                    PATTERN[(item.id() + i) % PATTERN.length],
                    i == 0 ? Confidence.LOW : Confidence.HIGH, // the first food is "unsure", so staff review it
                    "(mock) " + item.name() + " partially eaten."));
        }
        var analysis = new TrayAnalysis("(mock) Gemini was not called.", true, ImageQuality.OK, ImageQuality.OK,
                estimates, List.of(), "Mock analysis: Gemini was not called.");
        return new AnalysisResult(analysis, "mock", "mock");
    }

    @Override
    public BeforeCheck checkBefore(List<MenuItem> servedItems, byte[] before) {
        List<BeforeItemCheck> items = servedItems.stream()
                .map(item -> new BeforeItemCheck(item.id(), true, "(mock) " + item.name() + " present", Confidence.HIGH))
                .toList();
        return new BeforeCheck("(mock) Full tray visible.", ImageQuality.OK, items, List.of());
    }

    @Override
    public HealthAssessment assessHealth(String profile, String nutrients, String signals) {
        return new HealthAssessment(
                List.of(new HealthAssessment.Flag("Anemia", "medium",
                        "(mock) Average iron intake is below the recommended minimum.")),
                List.of(new HealthAssessment.Recommendation("Review with doctor", "(mock) Consider a serum ferritin test.")),
                List.of("Minced beef with gravy", "Spinach (creamed)"),
                "(mock) Gemini was not called. This is placeholder decision-support text.");
    }
}
