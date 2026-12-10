package com.freelancecommandcenter.ai.adapter.out.persistence;

import com.freelancecommandcenter.ai.application.port.out.ModelClient.TokenUsage;
import com.freelancecommandcenter.ai.application.port.out.UsageLog;
import com.freelancecommandcenter.shared.id.Uuids;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import java.time.Clock;
import org.springframework.stereotype.Component;

@Component
class UsagePersistenceAdapter implements UsageLog {

    private final UsageJpaRepository usage;
    private final Clock clock;

    UsagePersistenceAdapter(UsageJpaRepository usage, Clock clock) {
        this.usage = usage;
        this.clock = clock;
    }

    @Override
    public void record(WorkspaceId workspace, String task, String model, TokenUsage tokens) {
        usage.save(new UsageEntity(
                Uuids.v7(),
                workspace.value(),
                task,
                model,
                tokens.inputTokens(),
                tokens.outputTokens(),
                tokens.cacheWriteTokens(),
                tokens.cacheReadTokens(),
                clock.instant()));
    }
}
