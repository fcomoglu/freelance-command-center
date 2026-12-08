package com.freelancecommandcenter;

import static org.assertj.core.api.Assertions.assertThat;

import com.freelancecommandcenter.shared.platform.PlatformCode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Every platform has a name under {@code platforms.} in each client locale, so clients never show a bare code. */
class PlatformNameTranslationsTest {

    private static final Path LOCALES = Path.of("../../packages/i18n/locales");

    @ParameterizedTest
    @ValueSource(strings = {"en", "tr"})
    void everyPlatformHasAName(String language) throws IOException {
        JsonNode names = JsonMapper.builder()
                .build()
                .readTree(Files.readString(LOCALES.resolve(language).resolve("common.json")))
                .path("platforms");

        assertThat(Arrays.stream(PlatformCode.values())
                        .map(PlatformCode::value)
                        .filter(code -> !names.path(code).isString()
                                || names.path(code).asString().isBlank())
                        .toList())
                .as("platforms without a name in %s", language)
                .isEmpty();
    }
}
