package com.freelancecommandcenter.profile.adapter.in.web;

import com.freelancecommandcenter.profile.application.ProfileUseCase;
import com.freelancecommandcenter.profile.domain.Profile;
import com.freelancecommandcenter.shared.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Profile")
@RestController
class ProfileController {

    private final ProfileUseCase profiles;

    ProfileController(ProfileUseCase profiles) {
        this.profiles = profiles;
    }

    @Operation(
            summary = "The workspace's profile",
            description = "Empty until the user writes one.",
            security = @SecurityRequirement(name = "bearer"))
    @GetMapping("/api/v1/profile")
    ProfileResponse get(AuthenticatedUser caller) {
        return toResponse(profiles.get(caller.workspaceId()));
    }

    @Operation(summary = "Replace the workspace's profile", security = @SecurityRequirement(name = "bearer"))
    @PutMapping("/api/v1/profile")
    ProfileResponse change(AuthenticatedUser caller, @Valid @RequestBody ProfileRequest request) {
        return toResponse(profiles.change(caller.workspaceId(), request.text()));
    }

    private static ProfileResponse toResponse(Profile profile) {
        return new ProfileResponse(profile.text());
    }

    @Schema(
            name = "ProfileRequest",
            requiredProperties = {"text"})
    record ProfileRequest(
            @Schema(description = "Experience, projects and rates in the user's own words; empty removes the profile")
            @NotNull
            @Size(max = Profile.MAX_LENGTH)
            String text) {}

    @Schema(
            name = "Profile",
            requiredProperties = {"text"})
    record ProfileResponse(
            @Schema(description = "Without surrounding white space; empty when the user has not written one")
            String text) {}
}
