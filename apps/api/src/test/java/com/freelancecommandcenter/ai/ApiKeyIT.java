package com.freelancecommandcenter.ai;

import static org.assertj.core.api.Assertions.assertThat;

import com.freelancecommandcenter.ApiClient;
import com.freelancecommandcenter.IntegrationTest;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
class ApiKeyIT {

    private static final String KEY = "sk-ant-api03-ApiKeyIT0123456789-9q7Z";

    @Autowired
    private ApiClient api;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void aSavedKeyIsStoredEncryptedShownOnlyByItsHintAndCanBeRemoved() {
        HttpHeaders user = api.newSignedInUser();
        HttpHeaders other = api.newSignedInUser();
        assertThat(api.get("/api/v1/ai-key", user).getBody()).containsEntry("saved", false);

        ResponseEntity<Map<String, Object>> saved = api.put("/api/v1/ai-key", Map.of("key", KEY), user);
        assertThat(saved.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(saved.getBody()).containsEntry("saved", true).containsEntry("hint", "9q7Z");
        assertThat(api.get("/api/v1/ai-key", user).getBody())
                .containsEntry("saved", true)
                .containsEntry("hint", "9q7Z");
        assertThat(api.get("/api/v1/ai-key", other).getBody()).containsEntry("saved", false);

        byte[] stored = jdbc.queryForObject(
                "select ciphertext from ai.api_keys where workspace_id = ?",
                byte[].class,
                api.workspaceOf(user).value());
        assertThat(new String(stored, java.nio.charset.StandardCharsets.ISO_8859_1))
                .doesNotContain("ApiKeyIT");

        assertThat(api.delete("/api/v1/ai-key", user).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        assertThat(api.get("/api/v1/ai-key", user).getBody()).containsEntry("saved", false);
    }

    @Test
    void aMalformedKeyOrOneAnthropicRefusesIsNotSaved() {
        HttpHeaders user = api.newSignedInUser();

        ResponseEntity<Map<String, Object>> malformed = api.put("/api/v1/ai-key", Map.of("key", "my-key"), user);
        assertThat(malformed.getStatusCode().is4xxClientError()).isTrue();
        assertThat(malformed.getBody()).containsEntry("code", "ai.key_invalid");

        ResponseEntity<Map<String, Object>> refused =
                api.put("/api/v1/ai-key", Map.of("key", "sk-ant-api03-rejected-0123456789"), user);
        assertThat(refused.getStatusCode().is4xxClientError()).isTrue();
        assertThat(refused.getBody()).containsEntry("code", "ai.key_rejected");
        assertThat(api.get("/api/v1/ai-key", user).getBody()).containsEntry("saved", false);
    }
}
