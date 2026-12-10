package com.freelancecommandcenter.ai.adapter.out.persistence;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "ai", name = "api_keys")
class ApiKeyEntity {

    @Id
    private UUID workspaceId;

    private byte[] nonce;
    private byte[] ciphertext;
    private Instant updatedAt;

    protected ApiKeyEntity() {}

    ApiKeyEntity(UUID workspaceId, byte[] nonce, byte[] ciphertext, Instant updatedAt) {
        this.workspaceId = workspaceId;
        this.nonce = nonce;
        this.ciphertext = ciphertext;
        this.updatedAt = updatedAt;
    }

    byte[] nonce() {
        return nonce;
    }

    byte[] ciphertext() {
        return ciphertext;
    }
}
