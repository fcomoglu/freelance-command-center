package com.freelancecommandcenter.ai.adapter.out.claude;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonSchemaLocalValidation;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.PermissionDeniedException;
import com.anthropic.errors.UnauthorizedException;
import com.anthropic.models.beta.AnthropicBeta;
import com.anthropic.models.beta.messages.BetaCacheControlEphemeral;
import com.anthropic.models.beta.messages.BetaOutputConfig;
import com.anthropic.models.beta.messages.BetaStopReason;
import com.anthropic.models.beta.messages.BetaTextBlockParam;
import com.anthropic.models.beta.messages.BetaUsage;
import com.anthropic.models.beta.messages.MessageCreateParams;
import com.anthropic.models.beta.messages.StructuredMessage;
import com.anthropic.models.beta.messages.StructuredMessageCreateParams;
import com.anthropic.models.beta.messages.StructuredOutputConfig;
import com.freelancecommandcenter.ai.api.Prompt;
import com.freelancecommandcenter.ai.application.AiProperties;
import com.freelancecommandcenter.ai.application.port.out.KeyVerifier;
import com.freelancecommandcenter.ai.application.port.out.ModelClient;
import com.freelancecommandcenter.ai.domain.ApiKey;
import com.freelancecommandcenter.shared.error.DomainException;
import com.freelancecommandcenter.shared.error.ErrorKind;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Calls Claude through the official SDK. The instructions and the context form a cached prefix, so repeated calls of a
 * task for the same user pay the full input price only for what changes. A request the model declines is retried on a
 * fallback model chosen by the API ({@code fallbacks: "default"}). Every call uses the key of the user it is made for,
 * through a client built for that call, so no key outlives its request in memory.
 */
@Component
class ClaudeModelClient implements ModelClient, KeyVerifier {

    private static final Logger log = LoggerFactory.getLogger(ClaudeModelClient.class);

    private final AiProperties properties;

    ClaudeModelClient(AiProperties properties) {
        this.properties = properties;
    }

    @Override
    public void verify(ApiKey key) {
        call(key, "key check", client -> client.models().retrieve(properties.model()));
    }

    @Override
    public <T> Reply<T> complete(ApiKey key, Prompt<T> prompt, String effort) {
        StructuredMessage<T> message =
                call(key, prompt.task(), client -> client.beta().messages().create(request(prompt, effort)));
        if (message.stopReason().filter(BetaStopReason.REFUSAL::equals).isPresent()) {
            throw new DomainException(ErrorKind.INVALID, "ai.declined", "The language model declined the request");
        }
        if (message.stopReason().filter(BetaStopReason.MAX_TOKENS::equals).isPresent()) {
            log.warn("Claude answer for task {} hit the token limit", prompt.task());
            throw new DomainException(ErrorKind.UNAVAILABLE, "ai.failed", "The answer did not fit the token limit");
        }
        T answer = message.content().stream()
                .flatMap(block -> block.text().stream())
                .map(text -> text.text())
                .findFirst()
                .orElseThrow(() -> new DomainException(ErrorKind.UNAVAILABLE, "ai.failed", "The answer had no text"));
        return new Reply<>(answer, message.model().asString(), usage(message.usage()));
    }

    <T> StructuredMessageCreateParams<T> request(Prompt<T> prompt, String effort) {
        StructuredMessageCreateParams.Builder<T> request = MessageCreateParams.builder()
                .model(properties.model())
                .maxTokens(properties.maxTokens())
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .fallbacksDefault()
                .outputConfig(StructuredOutputConfig.<T>builder()
                        .format(prompt.answer(), JsonSchemaLocalValidation.YES)
                        .effort(effort(effort))
                        .build());
        return request.system(MessageCreateParams.System.ofBetaTextBlockParams(system(prompt)))
                .addUserMessage(prompt.input())
                .build();
    }

    /** The instructions, then the context when there is one; the cache breakpoint closes the last of them. */
    private static List<BetaTextBlockParam> system(Prompt<?> prompt) {
        BetaCacheControlEphemeral cached = BetaCacheControlEphemeral.builder().build();
        BetaTextBlockParam.Builder instructions = BetaTextBlockParam.builder().text(prompt.instructions());
        if (prompt.context().isBlank()) {
            return List.of(instructions.cacheControl(cached).build());
        }
        return List.of(
                instructions.build(),
                BetaTextBlockParam.builder()
                        .text(prompt.context())
                        .cacheControl(cached)
                        .build());
    }

    private static Optional<BetaOutputConfig.Effort> effort(String effort) {
        return Optional.ofNullable(effort).filter(value -> !value.isBlank()).map(BetaOutputConfig.Effort::of);
    }

    private static TokenUsage usage(BetaUsage usage) {
        return new TokenUsage(
                usage.inputTokens(),
                usage.outputTokens(),
                usage.cacheCreationInputTokens().orElse(0L),
                usage.cacheReadInputTokens().orElse(0L));
    }

    private <R> R call(ApiKey key, String task, Function<AnthropicClient, R> request) {
        AnthropicClient client = AnthropicOkHttpClient.builder()
                .apiKey(key.value())
                .timeout(properties.timeout())
                .build();
        try {
            return request.apply(client);
        } catch (UnauthorizedException | PermissionDeniedException e) {
            throw new DomainException(ErrorKind.INVALID, "ai.key_rejected", "Anthropic refused the API key");
        } catch (AnthropicException e) {
            log.warn("Claude call for {} failed: {}", task, e.getMessage());
            throw new DomainException(ErrorKind.UNAVAILABLE, "ai.failed", "The language model call failed");
        } finally {
            client.close();
        }
    }
}
