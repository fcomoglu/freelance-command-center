package com.freelancecommandcenter.ai.application.port.out;

import com.freelancecommandcenter.ai.domain.ApiKey;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import java.util.Optional;

/** Keeps each workspace's API key, encrypted at rest. */
public interface ApiKeyStore {

    /** Whether keys can be stored at all: false when the server has no key encryption key. */
    boolean enabled();

    Optional<ApiKey> find(WorkspaceId workspace);

    void save(WorkspaceId workspace, ApiKey key);

    void delete(WorkspaceId workspace);
}
