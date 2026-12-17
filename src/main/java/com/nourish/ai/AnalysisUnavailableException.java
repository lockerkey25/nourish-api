package com.nourish.ai;

/** The AI could not give an answer (it is down, over its limit, or returned nonsense). The route turns it into a 503. */
public class AnalysisUnavailableException extends RuntimeException {

    public AnalysisUnavailableException(String message) {
        super(message);
    }
}
