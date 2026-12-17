package com.nourish.ai;

/**
 * An analysis, with where it came from.
 *
 * @param source "gemini" (a fresh answer), "cache" (a saved answer for identical photos, used when
 *               Gemini is down) or "mock" (no AI was called)
 * @param model  the model that answered, or "cache" or "mock"
 */
public record AnalysisResult(TrayAnalysis analysis, String source, String model) {}
