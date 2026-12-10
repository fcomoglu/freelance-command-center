package com.freelancecommandcenter.ai.application.port.out;

import com.freelancecommandcenter.ai.api.Prompt;

/** Calls the language model provider. */
public interface ModelClient {

    /**
     * @param effort the configured effort of the prompt's task, or {@code null} for the model's default
     * @throws com.freelancecommandcenter.shared.error.DomainException {@code ai.declined} or {@code ai.failed}; the
     *     tokens of a declined call are not reported
     */
    <T> Reply<T> complete(Prompt<T> prompt, String effort);

    /** The answer, the model that gave it (another one when the configured model declined) and the tokens used. */
    record Reply<T>(T answer, String model, TokenUsage usage) {}

    record TokenUsage(long inputTokens, long outputTokens, long cacheWriteTokens, long cacheReadTokens) {}
}
