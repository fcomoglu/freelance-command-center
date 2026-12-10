package com.freelancecommandcenter.profile.application;

import com.freelancecommandcenter.profile.api.ProfileLookup;
import com.freelancecommandcenter.profile.application.port.out.ProfileRepository;
import com.freelancecommandcenter.profile.domain.Profile;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads and changes the profile of a workspace. */
@Service
public class ProfileUseCase implements ProfileLookup {

    private final ProfileRepository profiles;

    ProfileUseCase(ProfileRepository profiles) {
        this.profiles = profiles;
    }

    @Transactional(readOnly = true)
    public Profile get(WorkspaceId workspaceId) {
        return profiles.find(workspaceId).orElseGet(() -> Profile.emptyFor(workspaceId));
    }

    @Override
    @Transactional(readOnly = true)
    public String textOf(WorkspaceId workspace) {
        return get(workspace).text();
    }

    @Transactional
    public Profile change(WorkspaceId workspaceId, String text) {
        Profile profile = get(workspaceId);
        profile.change(text);
        profiles.save(profile);
        return profile;
    }
}
