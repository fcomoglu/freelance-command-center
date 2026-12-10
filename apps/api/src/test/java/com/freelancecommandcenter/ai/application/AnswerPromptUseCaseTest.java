package com.freelancecommandcenter.ai.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.freelancecommandcenter.ai.api.Prompt;
import com.freelancecommandcenter.ai.application.port.out.ApiKeyStore;
import com.freelancecommandcenter.ai.application.port.out.ModelClient;
import com.freelancecommandcenter.ai.application.port.out.ModelClient.TokenUsage;
import com.freelancecommandcenter.ai.application.port.out.UsageLog;
import com.freelancecommandcenter.ai.domain.ApiKey;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AnswerPromptUseCaseTest {

    private static final TokenUsage TOKENS = new TokenUsage(1200, 300, 1000, 0);
    private static final ApiKey KEY = new ApiKey("sk-ant-api03-0123456789abcdefWXYZ");

    private final List<String> calls = new ArrayList<>();
    private final List<String> recorded = new ArrayList<>();
    private final Map<WorkspaceId, ApiKey> saved = new HashMap<>();
    private final ApiKeyStore keys = new ApiKeyStore() {
        @Override
        public boolean enabled() {
            return true;
        }

        @Override
        public Optional<ApiKey> find(WorkspaceId workspace) {
            return Optional.ofNullable(saved.get(workspace));
        }

        @Override
        public void save(WorkspaceId workspace, ApiKey key) {
            saved.put(workspace, key);
        }

        @Override
        public void delete(WorkspaceId workspace) {
            saved.remove(workspace);
        }
    };
    private final ModelClient client = new ModelClient() {
        @Override
        public <T> Reply<T> complete(ApiKey key, Prompt<T> prompt, String effort) {
            calls.add(key.hint() + " " + effort);
            return new Reply<>(prompt.answer().cast("answer"), "claude-opus-5-5", TOKENS);
        }
    };
    private final UsageLog usage = (workspace, task, model, tokens) -> recorded.add(task + " " + model + " " + tokens);
    private final AnswerPromptUseCase model = new AnswerPromptUseCase(
            new AiProperties("", "claude-opus-5-5", Map.of("proposal-draft", "high"), 32000, Duration.ofMinutes(5)),
            keys,
            client,
            usage);

    private final WorkspaceId workspace = WorkspaceId.newId();
    private final Prompt<String> prompt = new Prompt<>(workspace, "proposal-draft", "Write.", "", "Job", String.class);

    @Test
    void theAnswerUsesTheWorkspacesKeyAndTheTasksEffortAndItsTokensAreRecorded() {
        saved.put(workspace, KEY);

        assertThat(model.available(workspace)).isTrue();
        assertThat(model.answer(prompt)).isEqualTo("answer");
        assertThat(calls).containsExactly("WXYZ high");
        assertThat(recorded).containsExactly("proposal-draft claude-opus-5-5 " + TOKENS);
    }

    @Test
    void aWorkspaceWithoutAKeyCannotAskEvenWhenOthersHaveOne() {
        saved.put(WorkspaceId.newId(), KEY);

        assertThat(model.available(workspace)).isFalse();
        assertThatThrownBy(() -> model.answer(prompt)).extracting("code").isEqualTo("ai.key_missing");
        assertThat(calls).isEmpty();
    }
}
