package com.freelancecommandcenter.ai.application;

import com.freelancecommandcenter.ai.application.port.out.ApiKeyStore;
import com.freelancecommandcenter.ai.application.port.out.KeyVerifier;
import com.freelancecommandcenter.ai.domain.ApiKey;
import com.freelancecommandcenter.shared.error.DomainException;
import com.freelancecommandcenter.shared.error.ErrorKind;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Saves, shows and removes the API key a user brings for the AI features; the key itself is never returned. */
@Service
public class ApiKeyUseCase {

    private final ApiKeyStore keys;
    private final KeyVerifier verifier;

    ApiKeyUseCase(ApiKeyStore keys, KeyVerifier verifier) {
        this.keys = keys;
        this.verifier = verifier;
    }

    /** The hint of the saved key, empty when the workspace has none. */
    @Transactional(readOnly = true)
    public Optional<String> hint(WorkspaceId workspace) {
        return keys.enabled() ? keys.find(workspace).map(ApiKey::hint) : Optional.empty();
    }

    /** Checks the key with the provider, then replaces the workspace's key with it; returns its hint. */
    public String save(WorkspaceId workspace, String value) {
        if (!keys.enabled()) {
            throw new DomainException(ErrorKind.UNAVAILABLE, "ai.unavailable", "The server cannot store API keys");
        }
        ApiKey key = new ApiKey(value);
        verifier.verify(key);
        keys.save(workspace, key);
        return key.hint();
    }

    @Transactional
    public void remove(WorkspaceId workspace) {
        keys.delete(workspace);
    }
}
