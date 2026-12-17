package com.nourish.ai;

import com.nourish.meal.MenuItem;
import java.util.List;

/**
 * What the app asks of the AI. Two implementations: MockVision (fake, offline, always the same
 * answer) and GeminiVision (the real thing).
 *
 * An INTERFACE lists methods without writing them. Code that uses Vision does not care which
 * implementation it got, so tests and offline demos run without calling Gemini.
 *
 * The AI only describes what it sees. It never decides what is flagged and never writes a
 * resident's record: staff confirm every estimate.
 */
public interface Vision {

    /** Compares the BEFORE and AFTER photos of a tray against the foods that were served. */
    AnalysisResult analyzeTray(int mealId, List<MenuItem> servedItems, byte[] before, byte[] after);

    /** Looks at the BEFORE photo only: which served foods are there, and is anything extra? */
    BeforeCheck checkBefore(List<MenuItem> servedItems, byte[] before);

    /** Reviews a 30-day summary. The three texts are written for the AI to read. */
    HealthAssessment assessHealth(String profile, String nutrients, String signals);
}
