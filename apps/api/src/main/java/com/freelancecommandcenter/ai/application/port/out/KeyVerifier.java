package com.freelancecommandcenter.ai.application.port.out;

import com.freelancecommandcenter.ai.domain.ApiKey;

/** Checks a key with the provider before it is stored. */
public interface KeyVerifier {

    /**
     * @throws com.freelancecommandcenter.shared.error.DomainException {@code ai.key_rejected} when the provider refuses
     *     the key, {@code ai.failed} when the provider cannot be reached
     */
    void verify(ApiKey key);
}
