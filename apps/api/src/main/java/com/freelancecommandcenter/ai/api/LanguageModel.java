package com.freelancecommandcenter.ai.api;

import com.freelancecommandcenter.shared.id.WorkspaceId;

/**
 * Answers prompts with structured data, paid by the API key the workspace's user saved. Calls take seconds to minutes,
 * so callers run them off the request thread.
 */
public interface LanguageModel {

    /** Whether the workspace has saved an API key; without one {@link #answer} fails with {@code ai.key_missing}. */
    boolean available(WorkspaceId workspace);

    /**
     * Asks the model and returns its answer.
     *
     * @throws com.freelancecommandcenter.shared.error.DomainException {@code ai.key_missing} when the prompt's workspace
     *     has no API key, {@code ai.key_rejected} when the provider refuses it, {@code ai.declined} when the model
     *     declines the request, {@code ai.failed} when the call fails
     */
    <T> T answer(Prompt<T> prompt);
}
