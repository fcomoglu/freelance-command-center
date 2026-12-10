package com.freelancecommandcenter;

import com.freelancecommandcenter.ai.api.LanguageModel;
import com.freelancecommandcenter.ai.api.Prompt;
import com.freelancecommandcenter.shared.error.DomainException;
import com.freelancecommandcenter.shared.error.ErrorKind;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.databind.json.JsonMapper;

/**
 * Stands in for Claude in integration tests: answers every prompt with the JSON given to {@link #answerWith}, parsed
 * into the prompt's answer type as the real client does, and records the prompts it was asked.
 */
public class FakeLanguageModel implements LanguageModel {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final List<Prompt<?>> prompts = new ArrayList<>();
    private volatile boolean available = true;
    private volatile String answer = "{}";
    private volatile String failure;

    @Override
    public boolean available(WorkspaceId workspace) {
        return available;
    }

    @Override
    public synchronized <T> T answer(Prompt<T> prompt) {
        if (!available) {
            throw new DomainException(ErrorKind.INVALID, "ai.key_missing", "No API key");
        }
        prompts.add(prompt);
        if (failure != null) {
            throw new DomainException(ErrorKind.UNAVAILABLE, failure, "Fake failure");
        }
        return JSON.readValue(answer, prompt.answer());
    }

    /** Answers with this JSON from now on, and makes the model available. */
    public void answerWith(String json) {
        available = true;
        answer = json;
        failure = null;
    }

    /** Fails every call with this error code from now on. */
    public void failWith(String code) {
        failure = code;
    }

    /** Whether every workspace has an API key. */
    public void setAvailable(boolean available) {
        this.available = available;
    }

    public synchronized List<Prompt<?>> prompts() {
        return List.copyOf(prompts);
    }
}
