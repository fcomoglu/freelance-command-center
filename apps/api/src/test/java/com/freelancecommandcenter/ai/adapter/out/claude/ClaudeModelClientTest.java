package com.freelancecommandcenter.ai.adapter.out.claude;

import static org.assertj.core.api.Assertions.assertThat;

import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaTextBlockParam;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.freelancecommandcenter.ai.api.Prompt;
import com.freelancecommandcenter.ai.application.AiProperties;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ClaudeModelClientTest {

    private final ClaudeModelClient client =
            new ClaudeModelClient(new AiProperties("key", "claude-opus-5-5", Map.of(), 32000, Duration.ofMinutes(5)));

    record Answer(String text) {}

    @Test
    void theInstructionsAndTheContextAreACachedPrefixBeforeTheInput() {
        MessageCreateParams request =
                client.request(prompt("Profile text"), "high").rawParams();

        List<BetaTextBlockParam> system = request.system().orElseThrow().asBetaTextBlockParams();
        assertThat(system).extracting(BetaTextBlockParam::text).containsExactly("Write a proposal.", "Profile text");
        assertThat(system.get(0).cacheControl()).isEmpty();
        assertThat(system.get(1).cacheControl()).isPresent();
        assertThat(request.messages()).hasSize(1);
        assertThat(request.model().asString()).isEqualTo("claude-opus-5-5");
        assertThat(request.maxTokens()).isEqualTo(32000);
        assertThat(request.fallbacks()).isPresent();
        BetaOutputConfig output = request.outputConfig().orElseThrow();
        assertThat(output.effort()).contains(BetaOutputConfig.Effort.HIGH);
        assertThat(output.format()).isPresent();
    }

    @Test
    void withoutContextTheInstructionsCloseTheCachedPrefixAndTheModelChoosesTheEffort() {
        MessageCreateParams request = client.request(prompt(" "), null).rawParams();

        List<BetaTextBlockParam> system = request.system().orElseThrow().asBetaTextBlockParams();
        assertThat(system)
                .singleElement()
                .satisfies(block -> assertThat(block.cacheControl()).isPresent());
        assertThat(request.outputConfig().orElseThrow().effort()).isEmpty();
    }

    private static Prompt<Answer> prompt(String context) {
        return new Prompt<>(WorkspaceId.newId(), "proposal-draft", "Write a proposal.", context, "Job", Answer.class);
    }
}
