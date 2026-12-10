package com.freelancecommandcenter.ai.application;

import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings of the AI module ({@code fcc.ai.*}).
 *
 * @param keyEncryptionKey Base64 of the 256-bit AES key that encrypts the users' API keys at rest; empty turns AI
 *     features off
 * @param model the Claude model every task uses
 * @param efforts effort per task ({@code low}, {@code medium}, {@code high}, {@code xhigh}, {@code max}); a task
 *     without an entry uses the model's default
 * @param maxTokens the most tokens an answer may use, thinking included
 * @param timeout how long one call may take
 */
@ConfigurationProperties("fcc.ai")
public record AiProperties(
        @DefaultValue("") String keyEncryptionKey,
        @DefaultValue("claude-opus-5-5") String model,
        @DefaultValue Map<String, String> efforts,
        @DefaultValue("32000") long maxTokens,
        @DefaultValue("5m") Duration timeout) {}
