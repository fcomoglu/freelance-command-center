package com.freelancecommandcenter.ai.application.port.out;

import com.freelancecommandcenter.ai.api.Prompt;
import com.freelancecommandcenter.ai.domain.ApiKey;

/** Calls the language model provider. */
public interface ModelClient {

    /**
     * @param key the key of the workspace the prompt belongs to; its account pays for the call
     * @param effort the configured effort of the prompt's task, or {@code null} for the model's default
     * @throws com.freelancecommandcenter.shared.error.DomainException {@code ai.key_rejected}, {@code ai.declined} or
     *     {@code ai.failed}; the tokens of a declined call are not reported
     */
    <T> Reply<T> complete(ApiKey key, Prompt<T> prompt, String effort);

    /** The answer, the model that gave it (another one when the configured model declined) and the tokens used. */
    record Reply<T>(T answer, String model, TokenUsage usage) {}

    record TokenUsage(long inputTokens, long outputTokens, long cacheWriteTokens, long cacheReadTokens) {}
}
