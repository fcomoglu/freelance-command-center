package com.freelancecommandcenter.ai.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ApiKeyTest {

    @Test
    void aKeyIsStrippedAndShowsOnlyItsHint() {
        ApiKey key = new ApiKey("  sk-ant-api03-0123456789abcdefWXYZ\n");

        assertThat(key.value()).isEqualTo("sk-ant-api03-0123456789abcdefWXYZ");
        assertThat(key.hint()).isEqualTo("WXYZ");
        assertThat(key.toString()).doesNotContain("0123456789").endsWith("WXYZ]");
    }

    @Test
    void textThatIsNotAnAnthropicKeyIsRejected() {
        for (String value :
                new String[] {"", "sk-ant-short", "sk-proj-0123456789abcdef0123", "sk-ant-has space 0123456789"}) {
            assertThatThrownBy(() -> new ApiKey(value)).extracting("code").isEqualTo("ai.key_invalid");
        }
    }
}
