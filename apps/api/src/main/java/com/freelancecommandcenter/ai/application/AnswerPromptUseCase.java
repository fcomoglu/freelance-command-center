package com.freelancecommandcenter.ai.application;

import com.freelancecommandcenter.ai.api.LanguageModel;
import com.freelancecommandcenter.ai.api.Prompt;
import com.freelancecommandcenter.ai.application.port.out.ApiKeyStore;
import com.freelancecommandcenter.ai.application.port.out.ModelClient;
import com.freelancecommandcenter.ai.application.port.out.ModelClient.Reply;
import com.freelancecommandcenter.ai.application.port.out.UsageLog;
import com.freelancecommandcenter.ai.domain.ApiKey;
import com.freelancecommandcenter.shared.error.DomainException;
import com.freelancecommandcenter.shared.error.ErrorKind;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import org.springframework.stereotype.Service;

/**
 * The module's {@link LanguageModel}: calls the model with the workspace's own key and the task's effort, and records
 * what the call used.
 */
@Service
public class AnswerPromptUseCase implements LanguageModel {

    private final AiProperties properties;
    private final ApiKeyStore keys;
    private final ModelClient model;
    private final UsageLog usage;

    AnswerPromptUseCase(AiProperties properties, ApiKeyStore keys, ModelClient model, UsageLog usage) {
        this.properties = properties;
        this.keys = keys;
        this.model = model;
        this.usage = usage;
    }

    @Override
    public boolean available(WorkspaceId workspace) {
        return keys.enabled() && keys.find(workspace).isPresent();
    }

    @Override
    public <T> T answer(Prompt<T> prompt) {
        ApiKey key = keys.enabled() ? keys.find(prompt.workspace()).orElse(null) : null;
        if (key == null) {
            throw new DomainException(ErrorKind.INVALID, "ai.key_missing", "The workspace has no API key");
        }
        Reply<T> reply = model.complete(key, prompt, properties.efforts().get(prompt.task()));
        usage.record(prompt.workspace(), prompt.task(), reply.model(), reply.usage());
        return reply.answer();
    }
}
