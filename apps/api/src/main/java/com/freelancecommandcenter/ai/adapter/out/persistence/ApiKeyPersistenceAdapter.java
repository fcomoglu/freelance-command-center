package com.freelancecommandcenter.ai.adapter.out.persistence;

import com.freelancecommandcenter.ai.adapter.out.persistence.KeyCipher.Sealed;
import com.freelancecommandcenter.ai.application.AiProperties;
import com.freelancecommandcenter.ai.application.port.out.ApiKeyStore;
import com.freelancecommandcenter.ai.domain.ApiKey;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import java.security.GeneralSecurityException;
import java.time.Clock;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
class ApiKeyPersistenceAdapter implements ApiKeyStore {

    private static final Logger log = LoggerFactory.getLogger(ApiKeyPersistenceAdapter.class);

    private final ApiKeyJpaRepository keys;
    private final Clock clock;
    private final KeyCipher cipher;

    ApiKeyPersistenceAdapter(ApiKeyJpaRepository keys, Clock clock, AiProperties properties) {
        this.keys = keys;
        this.clock = clock;
        this.cipher = properties.keyEncryptionKey().isBlank() ? null : new KeyCipher(properties.keyEncryptionKey());
    }

    @Override
    public boolean enabled() {
        return cipher != null;
    }

    @Override
    public Optional<ApiKey> find(WorkspaceId workspace) {
        return keys.findById(workspace.value()).flatMap(entity -> {
            try {
                return Optional.of(
                        new ApiKey(cipher.open(workspace.value(), new Sealed(entity.nonce(), entity.ciphertext()))));
            } catch (GeneralSecurityException e) {
                // A changed key encryption key makes stored keys unreadable; the user saves theirs again.
                log.warn("The API key of workspace {} cannot be decrypted", workspace.value());
                return Optional.empty();
            }
        });
    }

    @Override
    public void save(WorkspaceId workspace, ApiKey key) {
        Sealed sealed = cipher.seal(workspace.value(), key.value());
        keys.save(new ApiKeyEntity(workspace.value(), sealed.nonce(), sealed.ciphertext(), clock.instant()));
    }

    @Override
    public void delete(WorkspaceId workspace) {
        keys.deleteById(workspace.value());
    }
}
