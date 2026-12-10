package com.freelancecommandcenter.ai.api;

/** Answers prompts with structured data; calls take seconds to minutes, so callers run them off the request thread. */
public interface LanguageModel {

    /** False when no model is configured; {@link #answer} then fails with {@code ai.unavailable}. */
    boolean available();

    /**
     * Asks the model and returns its answer.
     *
     * @throws com.freelancecommandcenter.shared.error.DomainException {@code ai.unavailable} when no model is
     *     configured, {@code ai.declined} when the model declines the request, {@code ai.failed} when the call fails
     */
    <T> T answer(Prompt<T> prompt);
}
