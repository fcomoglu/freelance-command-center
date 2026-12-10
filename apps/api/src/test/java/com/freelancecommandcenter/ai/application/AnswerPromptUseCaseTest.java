package com.freelancecommandcenter.ai.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.freelancecommandcenter.ai.api.Prompt;
import com.freelancecommandcenter.ai.application.port.out.ModelClient;
import com.freelancecommandcenter.ai.application.port.out.ModelClient.TokenUsage;
import com.freelancecommandcenter.ai.application.port.out.UsageLog;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AnswerPromptUseCaseTest {

    private static final TokenUsage TOKENS = new TokenUsage(1200, 300, 1000, 0);

    private final List<String> efforts = new ArrayList<>();
    private final List<String> recorded = new ArrayList<>();
    private final ModelClient client = new ModelClient() {
        @Override
        public <T> Reply<T> complete(Prompt<T> prompt, String effort) {
            efforts.add(effort);
            return new Reply<>(prompt.answer().cast("answer"), "claude-opus-5-5", TOKENS);
        }
    };
    private final UsageLog usage = (workspace, task, model, tokens) -> recorded.add(task + " " + model + " " + tokens);

    private final Prompt<String> prompt =
            new Prompt<>(WorkspaceId.newId(), "proposal-draft", "Write.", "", "Job", String.class);

    @Test
    void theAnswerUsesTheTasksEffortAndItsTokensAreRecorded() {
        AnswerPromptUseCase model = new AnswerPromptUseCase(properties("key"), client, usage);

        assertThat(model.available()).isTrue();
        assertThat(model.answer(prompt)).isEqualTo("answer");
        assertThat(efforts).containsExactly("high");
        assertThat(recorded).containsExactly("proposal-draft claude-opus-5-5 " + TOKENS);
    }

    @Test
    void withoutAnApiKeyTheModelIsUnavailable() {
        AnswerPromptUseCase model = new AnswerPromptUseCase(properties(""), client, usage);

        assertThat(model.available()).isFalse();
        assertThatThrownBy(() -> model.answer(prompt)).extracting("code").isEqualTo("ai.unavailable");
        assertThat(efforts).isEmpty();
    }

    private static AiProperties properties(String apiKey) {
        return new AiProperties(
                apiKey, "claude-opus-5-5", Map.of("proposal-draft", "high"), 32000, Duration.ofMinutes(5));
    }
}
