package com.freelancecommandcenter.ai.adapter.in.web;

import com.freelancecommandcenter.ai.application.ApiKeyUseCase;
import com.freelancecommandcenter.shared.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "AI key")
@RestController
class ApiKeyController {

    private final ApiKeyUseCase keys;

    ApiKeyController(ApiKeyUseCase keys) {
        this.keys = keys;
    }

    @Operation(
            summary = "Whether the user has saved an Anthropic API key",
            description = "The key itself is never returned, only its last characters.",
            security = @SecurityRequirement(name = "bearer"))
    @GetMapping("/api/v1/ai-key")
    ApiKeyResponse get(AuthenticatedUser caller) {
        return toResponse(keys.hint(caller.workspaceId()));
    }

    @Operation(
            summary = "Save the user's Anthropic API key",
            description =
                    "Checks the key with Anthropic, then stores it encrypted. AI features such as proposal drafts "
                            + "are billed to this key's account.",
            security = @SecurityRequirement(name = "bearer"))
    @PutMapping("/api/v1/ai-key")
    ApiKeyResponse save(AuthenticatedUser caller, @Valid @RequestBody ApiKeyRequest request) {
        return toResponse(Optional.of(keys.save(caller.workspaceId(), request.key())));
    }

    @Operation(summary = "Remove the user's Anthropic API key", security = @SecurityRequirement(name = "bearer"))
    @DeleteMapping("/api/v1/ai-key")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(AuthenticatedUser caller) {
        keys.remove(caller.workspaceId());
    }

    private static ApiKeyResponse toResponse(Optional<String> hint) {
        return new ApiKeyResponse(hint.isPresent(), hint.orElse(null));
    }

    @Schema(
            name = "ApiKeyRequest",
            requiredProperties = {"key"})
    record ApiKeyRequest(
            @Schema(description = "An Anthropic API key (`sk-ant-...`)") @NotNull @Size(max = 300)
            String key) {}

    @Schema(
            name = "ApiKey",
            requiredProperties = {"saved"})
    record ApiKeyResponse(
            boolean saved,

            @Schema(description = "The last four characters of the saved key")
            String hint) {}
}
