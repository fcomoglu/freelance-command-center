package com.freelancecommandcenter.ai.application;

import com.freelancecommandcenter.ai.api.LanguageModel;
import com.freelancecommandcenter.ai.api.Prompt;
import com.freelancecommandcenter.ai.application.port.out.ModelClient;
import com.freelancecommandcenter.ai.application.port.out.ModelClient.Reply;
import com.freelancecommandcenter.ai.application.port.out.UsageLog;
import com.freelancecommandcenter.shared.error.DomainException;
import com.freelancecommandcenter.shared.error.ErrorKind;
import org.springframework.stereotype.Service;

/** The module's {@link LanguageModel}: calls the model with the task's effort and records what the call used. */
@Service
public class AnswerPromptUseCase implements LanguageModel {

    private final AiProperties properties;
    private final ModelClient model;
    private final UsageLog usage;

    AnswerPromptUseCase(AiProperties properties, ModelClient model, UsageLog usage) {
        this.properties = properties;
        this.model = model;
        this.usage = usage;
    }

    @Override
    public boolean available() {
        return properties.configured();
    }

    @Override
    public <T> T answer(Prompt<T> prompt) {
        if (!available()) {
            throw new DomainException(ErrorKind.UNAVAILABLE, "ai.unavailable", "No language model is configured");
        }
        Reply<T> reply = model.complete(prompt, properties.efforts().get(prompt.task()));
        usage.record(prompt.workspace(), prompt.task(), reply.model(), reply.usage());
        return reply.answer();
    }
}
