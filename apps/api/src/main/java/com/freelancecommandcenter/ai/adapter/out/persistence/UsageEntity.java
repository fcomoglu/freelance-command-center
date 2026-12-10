package com.freelancecommandcenter.ai.adapter.out.persistence;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "ai", name = "usage")
class UsageEntity {

    @Id
    private UUID id;

    private UUID workspaceId;
    private String task;
    private String model;
    private long inputTokens;
    private long outputTokens;
    private long cacheWriteTokens;
    private long cacheReadTokens;
    private Instant createdAt;

    protected UsageEntity() {}

    UsageEntity(
            UUID id,
            UUID workspaceId,
            String task,
            String model,
            long inputTokens,
            long outputTokens,
            long cacheWriteTokens,
            long cacheReadTokens,
            Instant createdAt) {
        this.id = id;
        this.workspaceId = workspaceId;
        this.task = task;
        this.model = model;
        this.inputTokens = inputTokens;
        this.outputTokens = outputTokens;
        this.cacheWriteTokens = cacheWriteTokens;
        this.cacheReadTokens = cacheReadTokens;
        this.createdAt = createdAt;
    }
}
