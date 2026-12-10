package com.freelancecommandcenter.profile;

import static org.assertj.core.api.Assertions.assertThat;

import com.freelancecommandcenter.ApiClient;
import com.freelancecommandcenter.IntegrationTest;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@IntegrationTest
class ProfileIT {

    @Autowired
    ApiClient api;

    @Test
    void theProfileStartsEmptyAndBelongsToItsWorkspace() {
        HttpHeaders user = api.newSignedInUser();
        HttpHeaders other = api.newSignedInUser();

        assertThat(api.get("/api/v1/profile", user).getBody()).containsEntry("text", "");

        ResponseEntity<Map<String, Object>> changed =
                api.put("/api/v1/profile", Map.of("text", "  Senior backend developer, Java and PHP.\n"), user);

        assertThat(changed.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(api.get("/api/v1/profile", user).getBody())
                .containsEntry("text", "Senior backend developer, Java and PHP.");
        assertThat(api.get("/api/v1/profile", other).getBody()).containsEntry("text", "");
    }

    @Test
    void aTooLongProfileIsRejected() {
        HttpHeaders user = api.newSignedInUser();

        ResponseEntity<Map<String, Object>> tooLong =
                api.put("/api/v1/profile", Map.of("text", "x".repeat(8001)), user);

        assertThat(tooLong.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(ApiClient.errorFields(tooLong)).containsExactly("text");
    }
}
