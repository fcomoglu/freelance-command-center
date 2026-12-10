package com.freelancecommandcenter.profile.application.port.out;

import com.freelancecommandcenter.profile.domain.Profile;
import com.freelancecommandcenter.shared.id.WorkspaceId;
import java.util.Optional;

public interface ProfileRepository {

    Optional<Profile> find(WorkspaceId workspaceId);

    void save(Profile profile);
}
